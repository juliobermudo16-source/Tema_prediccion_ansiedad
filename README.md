# Predicción del gasto por ansiedad – app de registro de gastos

Proyecto de tesis: **Uso del modelo XGBoost para la predicción del gasto por ansiedad en estudiantes de la UNSCH, Ayacucho, 2027**
Autor: Julio Andrés Bermudo Aguilar · Escuela Profesional de Ingeniería de Sistemas · UNSCH

## ¿Qué es?
Una app Android (APK) que sirve como **instrumento de recolección de datos** de la tesis. El estudiante:
1. Comparte la captura de su pago de **Yape o Plin** (o la elige de la galería).
2. La app lee con **OCR (Google ML Kit)** el monto, la fecha y hora y el comercio.
3. El estudiante elige la categoría del gasto y marca con un toque su **nivel de ansiedad (0 a 4)** y si compró **para sentirse mejor**.
4. Los registros se guardan en el teléfono y se envían al servidor (Supabase / PostgreSQL).

La app **no da alertas ni consejos**: solo registra (diseño no experimental). Recordatorio diario a las 21:00.

## Descargar e instalar la APK
1. Ve a la pestaña **Releases** del repositorio y descarga `GastosUNSCH.apk` desde el celular.
2. Ábrela y permite «Instalar apps de fuentes desconocidas».
3. Ingresa tu código de participante (ej. `E001`).

Cada vez que se sube un cambio a `main`, **GitHub Actions** compila una APK nueva (pestaña *Actions*).

## Servidor (opcional)
Sin servidor, la app funciona guardando todo en el teléfono y exportando un CSV.
Para enviar los datos a la nube:
1. Crea un proyecto en Supabase y ejecuta `supabase/esquema.sql`.
2. En GitHub: *Settings → Secrets and variables → Actions*, crea `SUPABASE_URL` y `SUPABASE_ANON_KEY`.
3. Vuelve a ejecutar el workflow *Compilar APK*.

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
