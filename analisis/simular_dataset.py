"""Dataset SIMULADO de gastos de estudiantes de la UNSCH (sigue la ficha de registro de gastos de la tesis).
No son datos reales: sirve solo para practicar el pipeline (preparación, XGBoost, métricas, línea base).
"""
import numpy as np, pandas as pd
from datetime import datetime, timedelta

rng = np.random.default_rng(2027)
N_EST, DIAS = 100, 56
INICIO = datetime(2027, 8, 2)  # lunes 2 de agosto de 2027
SEM_EXAMEN = {4, 8}            # semanas de parciales (más ansiedad)

FACULTADES = ['Ingeniería de Minas, Geología y Civil', 'Ciencias de la Salud', 'Ciencias Económicas, Administrativas y Contables',
              'Ciencias Sociales', 'Ciencias de la Educación', 'Ciencias Agrarias', 'Ingeniería Química y Metalurgia', 'Derecho y Ciencias Políticas']
ESENCIALES = ['alimentacion_basica', 'transporte', 'estudios', 'vivienda', 'salud']
NO_ESENCIALES = ['comida_delivery', 'juegos_suscripciones', 'salidas', 'otros']
MONTO = {  # (mediana S/, dispersión lognormal)
    'alimentacion_basica': (9, .35), 'transporte': (2, .4), 'estudios': (6, .7), 'vivienda': (60, .6), 'salud': (12, .6),
    'comida_delivery': (18, .45), 'juegos_suscripciones': (12, .6), 'salidas': (22, .55), 'otros': (15, .7)}
sig = lambda x: 1 / (1 + np.exp(-x))

# ---------------- Estudiantes ----------------
est = []
for i in range(N_EST):
    gad = int(np.clip(rng.gamma(2.2, 3.2), 0, 21))
    conoc = int(np.clip(rng.binomial(7, .5 - .012 * (gad - 7)), 0, 7))
    comp = int(np.clip(round(rng.normal(26 - .35 * (gad - 7) + 1.2 * (conoc - 3.5), 5)), 8, 40))
    ingreso_cat = rng.choice(['<300', '300-600', '601-900', '>900'], p=[.25, .45, .2, .1])
    ingreso = {'<300': 250, '300-600': 450, '601-900': 750, '>900': 1000}[ingreso_cat] * rng.uniform(.85, 1.15)
    pago = rng.choice(['semanal', 'quincenal', 'mensual'], p=[.4, .3, .3])
    semanas = 8 if rng.random() > .12 else int(rng.integers(2, 8))  # algunos abandonan
    est.append(dict(codigo_participante=f'E{i + 1:03d}', sexo=rng.choice(['F', 'M']), edad=int(rng.integers(18, 27)),
                    facultad=rng.choice(FACULTADES), ingreso_mensual_cat=ingreso_cat, ingreso_mensual=round(ingreso),
                    frecuencia_ingreso=pago, dia_ingreso=int(rng.integers(0, 7)), gad7_inicial=gad,
                    conocimiento_fin=conoc, comportamiento_fin=comp, semanas_registro=semanas,
                    propension=rng.normal(0, .6)))
E = pd.DataFrame(est)

def dias_desde_ingreso(e, d):
    if e.frecuencia_ingreso == 'semanal':
        return (d - e.dia_ingreso) % 7
    if e.frecuencia_ingreso == 'quincenal':
        return (d - e.dia_ingreso) % 15
    return (d - e.dia_ingreso) % 30

# ---------------- Gastos ----------------
filas, gid = [], 0
for _, e in E.iterrows():
    hist = []  # (timestamp, monto)
    for d in range(e.semanas_registro * 7):
        fecha = INICIO + timedelta(days=d)
        semana = d // 7 + 1
        ddi = dias_desde_ingreso(e, d)
        ans_dia = (e.gad7_inicial / 21) * 3.0 + 0.2 + (0.8 if semana in SEM_EXAMEN else 0) + rng.normal(0, .55)
        n = rng.poisson(3.0 * (1.15 if ddi <= 1 else 1) * (0.85 if fecha.weekday() == 6 else 1))
        horas = np.sort(rng.choice(np.arange(6, 26), size=n, p=None) + rng.random(n))
        for h in horas:
            hora = h % 24
            ts = fecha + timedelta(hours=float(h))
            noche = 1 if (hora >= 20 or hora < 2) else 0
            ans = ans_dia + 0.45 * noche + rng.normal(0, .5)
            nivel = int(np.clip(round(ans), 0, 4))
            p_noes = sig(-0.9 + 0.55 * (ans - 1.5) + 0.9 * noche + 0.5 * (ddi <= 1)
                         - 0.06 * (e.comportamiento_fin - 26) + 0.4 * (e.ingreso_mensual > 700) + e.propension)
            if rng.random() < p_noes:
                cat = rng.choice(NO_ESENCIALES, p=[.45, .2, .2, .15] if noche else [.35, .2, .2, .25])
            else:
                cat = rng.choice(ESENCIALES, p=[.48, .3, .14, .03, .05])
            mejor = False
            if cat in NO_ESENCIALES:
                mejor = rng.random() < sig(-0.6 + 1.2 * (ans - 2) + 0.6 * noche - 0.25 * (e.conocimiento_fin - 3.5) + 0.5 * e.propension)
            med, s = MONTO[cat]
            monto = round(float(med * np.exp(rng.normal(0, s)) * (1.25 if mejor else 1) * (e.ingreso_mensual / 450) ** .3), 2)
            monto = max(monto, 0.5)
            dia_acum = sum(m for t, m in hist if t.date() == ts.date())
            sem_acum = sum(m for t, m in hist if (ts - t).days < 7 and t.isocalendar()[1] == ts.isocalendar()[1])
            g24 = sum(1 for t, _ in hist if (ts - t).total_seconds() <= 86400)
            if cat in ESENCIALES:
                clase = 'gasto_esencial'
            elif nivel >= 3 and mejor:
                clase = 'gasto_por_ansiedad'
            else:
                clase = 'no_esencial_sin_ansiedad'
            gid += 1
            filas.append(dict(id_gasto=f'G{gid:05d}', codigo_participante=e.codigo_participante, fecha_hora=ts.strftime('%Y-%m-%d %H:%M'),
                              semana=semana, hora=round(hora, 2), dia_semana=ts.weekday(), monto=monto, comercio_categoria=cat,
                              medio_pago=rng.choice(['Yape', 'Plin'], p=[.7, .3]), forma_registro='OCR' if rng.random() < .86 else 'manual',
                              dias_desde_ingreso=int(ddi), gasto_acumulado_dia=round(dia_acum, 2), gasto_acumulado_semana=round(sem_acum, 2),
                              gastos_24h=g24, gad7_inicial=e.gad7_inicial, conocimiento_fin=e.conocimiento_fin,
                              comportamiento_fin=e.comportamiento_fin, ingreso_mensual=e.ingreso_mensual,
                              nivel_ansiedad=nivel, para_sentirme_mejor=mejor, clase=clase))
            hist.append((ts, monto))
G = pd.DataFrame(filas)

# Exclusión: menos de 4 semanas de registro
excl = E.loc[E.semanas_registro < 4, 'codigo_participante']
G['excluido'] = G.codigo_participante.isin(excl)

# Verificación independiente (submuestra de 300, estratificada por clase)
G['verificacion'] = ''
val = G[~G.excluido]
idx = val.groupby('clase', group_keys=False).apply(lambda x: x.sample(min(len(x), 100), random_state=1)).index
G.loc[idx, 'verificacion'] = np.where(rng.random(len(idx)) < .93, 'concuerda', 'no_concuerda')

# División 70/15/15 agrupada por estudiante
ok = E.loc[~E.codigo_participante.isin(excl), 'codigo_participante'].sample(frac=1, random_state=7).tolist()
n = len(ok); ntr, nva = round(.7 * n), round(.15 * n)
conj = {c: 'entrenamiento' for c in ok[:ntr]} | {c: 'validacion' for c in ok[ntr:ntr + nva]} | {c: 'prueba' for c in ok[ntr + nva:]}
G['conjunto'] = G.codigo_participante.map(conj).fillna('excluido')

E = E.drop(columns=['propension'])
G.to_csv('dataset_gastos_simulado_UNSCH.csv', index=False, encoding='utf-8-sig')
E.to_csv('participantes_simulado_UNSCH.csv', index=False, encoding='utf-8-sig')
print(len(G), 'gastos;', len(E), 'estudiantes;', len(excl), 'excluidos')
print(G[~G.excluido].clase.value_counts(normalize=True).round(3))
print(G.conjunto.value_counts())
