# Predicción del gasto por ansiedad – app de registro de gastos

Proyecto de tesis: **Uso del modelo XGBoost para la predicción del gasto por ansiedad en estudiantes de la UNSCH, Ayacucho, 2027**
Autor: Julio Andrés Bermudo Aguilar · Escuela Profesional de Ingeniería de Sistemas · UNSCH

## ¿Qué es?
Una app Android (APK) que sirve como **instrumento de recolección de datos** de la tesis. El estudiante:
1. Comparte la captura de su pago de **Yape o Plin** (o la elige de la galería).
2. La app lee con **OCR (Google ML Kit)** el monto, la fecha y hora y el comercio.
3. El estudiante elige la categoría del gasto y marca con un toque su **nivel de ansiedad (0 a 4)** y si compró **para sentirse mejor**.
4. Los registros se guardan en el teléfono y se envían al servidor (Supabase / PostgreSQL).
5. «Registrar dinero que recibí» anota los ingresos (monto y fuente), para calcular los días desde que el estudiante recibe dinero.

La app **no da alertas ni consejos**: solo registra (diseño no experimental). Recordatorio diario a las 21:00.

## Descargar e instalar la APK
1. Ve a la pestaña **Releases** del repositorio y descarga `GastosUNSCH.apk` desde el celular.
2. Ábrela y permite «Instalar apps de fuentes desconocidas».
3. Ingresa tu código de participante (ej. `E001`).

Cada vez que se sube un cambio a `main`, **GitHub Actions** compila una APK nueva (pestaña *Actions*).

## Servidor
Los registros se envían a **Supabase** (PostgreSQL), proyecto `gastos-ansiedad-unsch` (São Paulo).
- Tablas: `gastos` e `ingresos` (`supabase/esquema.sql`).
- Seguridad: la app usa la clave pública *anon* y las políticas RLS **solo permiten insertar**; nadie puede leer los datos desde la app.
- La app sincroniza sola al abrirse, al guardar y cada noche; también con el botón «Sincronizar».
- Los datos se ven en el panel de Supabase → *Table Editor*.

## Análisis
`analisis/` contiene la simulación del plan de análisis con **datos simulados** (no son resultados de la tesis):
dataset simulado, script que lo genera y notebook con XGBoost, línea base, pruebas binomiales con Holm, Bootstrap y SHAP.

## Estructura
```
app/                     código de la app (Kotlin + Jetpack Compose)
supabase/esquema.sql     tablas del servidor
analisis/                simulación del análisis (Python)
.github/workflows/       compilación automática de la APK
```
