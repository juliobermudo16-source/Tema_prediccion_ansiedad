package pe.edu.unsch.gastos

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Envía al servidor (Supabase / PostgreSQL) los registros pendientes. Se llama desde un hilo de fondo. */
object Sincronizacion {

    fun servidorConfigurado(): Boolean = BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_KEY.isNotBlank()

    fun subir(almacen: Almacen): String {
        if (!servidorConfigurado()) return "Servidor no configurado: los datos quedan guardados en el teléfono. Usa «Exportar CSV»."
        val pendientes = almacen.gastos().filter { !it.sincronizado }
        val ingresos = almacen.ingresos().filter { !it.sincronizado }
        if (pendientes.isEmpty() && ingresos.isEmpty()) return "Todo está sincronizado."
        return try {
            if (pendientes.isNotEmpty()) {
                val arr = JSONArray(); pendientes.forEach { arr.put(it.toJson()) }
                enviar("registrar_gastos", arr)
                almacen.marcarSincronizados(pendientes.map { it.id }.toSet())
            }
            if (ingresos.isNotEmpty()) {
                val arr = JSONArray(); ingresos.forEach { arr.put(it.toJson()) }
                enviar("registrar_ingresos", arr)
                almacen.marcarIngresosSincronizados(ingresos.map { it.id }.toSet())
            }
            "Sincronizados: ${pendientes.size} gastos y ${ingresos.size} ingresos."
        } catch (e: Exception) {
            "No se pudo sincronizar. Revisa tu conexión a internet; se intentará de nuevo más tarde. (${e.message})"
        }
    }

    /** Llama a la función del servidor, que inserta los registros y omite los que ya existen. */
    private fun enviar(funcion: String, datos: JSONArray) {
        val cuerpo = JSONObject().put("datos", datos)
        val url = URL("${BuildConfig.SUPABASE_URL.trimEnd('/')}/rest/v1/rpc/$funcion")
        val con = url.openConnection() as HttpURLConnection
        try {
            con.requestMethod = "POST"
            con.connectTimeout = 15000
            con.readTimeout = 15000
            con.doOutput = true
            con.setRequestProperty("apikey", BuildConfig.SUPABASE_KEY)
            con.setRequestProperty("Authorization", "Bearer ${BuildConfig.SUPABASE_KEY}")
            con.setRequestProperty("Content-Type", "application/json")
                        con.outputStream.use { it.write(cuerpo.toString().toByteArray(Charsets.UTF_8)) }
            val codigo = con.responseCode
            if (codigo !in 200..299) {
                val error = con.errorStream?.bufferedReader()?.readText() ?: ""
                throw IllegalStateException("HTTP $codigo $error")
            }
        } finally {
            con.disconnect()
        }
    }
}

/** Recordatorio diario (21:00) para que el estudiante no olvide registrar y sincronizar. */
class RecordatorioWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        Sincronizacion.subir(Almacen(applicationContext))
        Recordatorio.mostrar(applicationContext)
        return Result.success()
    }
}

object Recordatorio {
    private const val CANAL = "recordatorio"

    fun programar(ctx: Context) {
        val ahora = Calendar.getInstance()
        val objetivo = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 21); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
            if (before(ahora)) add(Calendar.DAY_OF_MONTH, 1)
        }
        val retraso = objetivo.timeInMillis - ahora.timeInMillis
        val pedido = PeriodicWorkRequestBuilder<RecordatorioWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(retraso, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("recordatorio_diario", ExistingPeriodicWorkPolicy.KEEP, pedido)
    }

    @SuppressLint("MissingPermission")
    fun mostrar(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CANAL, "Recordatorio diario", NotificationManager.IMPORTANCE_DEFAULT))
        val n = NotificationCompat.Builder(ctx, CANAL)
            .setSmallIcon(android.R.drawable.ic_menu_edit)
            .setContentTitle("¿Registraste tus gastos de hoy?")
            .setContentText("Comparte tus capturas de Yape o Plin con la app. Toma unos segundos.")
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(ctx).notify(1, n)
    }
}
