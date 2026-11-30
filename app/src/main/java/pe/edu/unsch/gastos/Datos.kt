package pe.edu.unsch.gastos

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/** Un gasto, con los campos de la ficha de registro de gastos (Anexo C de la tesis). */
data class Gasto(
    val id: String = UUID.randomUUID().toString(),
    val codigoParticipante: String,
    val fechaHora: String,          // yyyy-MM-dd HH:mm
    val monto: Double,
    val comercio: String,
    val categoria: String,
    val medioPago: String,          // Yape | Plin
    val formaRegistro: String,      // OCR | manual
    val nivelAnsiedad: Int,         // 0 a 4 (solo para etiquetar)
    val paraSentirmeMejor: Boolean, // solo para etiquetar
    val creadoEn: String = ahora(),
    val sincronizado: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("codigo_participante", codigoParticipante)
        .put("fecha_hora", fechaHora)
        .put("monto", monto)
        .put("comercio", comercio)
        .put("comercio_categoria", categoria)
        .put("medio_pago", medioPago)
        .put("forma_registro", formaRegistro)
        .put("nivel_ansiedad", nivelAnsiedad)
        .put("para_sentirme_mejor", paraSentirmeMejor)
        .put("creado_en", creadoEn)

    companion object {
        fun fromJson(o: JSONObject) = Gasto(
            id = o.getString("id"),
            codigoParticipante = o.getString("codigo_participante"),
            fechaHora = o.getString("fecha_hora"),
            monto = o.getDouble("monto"),
            comercio = o.optString("comercio", ""),
            categoria = o.getString("comercio_categoria"),
            medioPago = o.getString("medio_pago"),
            formaRegistro = o.getString("forma_registro"),
            nivelAnsiedad = o.getInt("nivel_ansiedad"),
            paraSentirmeMejor = o.getBoolean("para_sentirme_mejor"),
            creadoEn = o.optString("creado_en", ahora()),
            sincronizado = o.optBoolean("sincronizado", false),
        )
    }
}

/** Momento en que el estudiante recibió dinero (para calcular dias_desde_ingreso). */
data class Ingreso(
    val id: String = UUID.randomUUID().toString(),
    val codigoParticipante: String,
    val fecha: String,
    val monto: Double,
    val fuente: String,             // Familia | Trabajo | Beca | Otro
    val sincronizado: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("codigo_participante", codigoParticipante)
        .put("fecha", fecha).put("monto", monto).put("fuente", fuente)
}

fun ahora(): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

/** Categorías de la tesis: las 5 primeras son esenciales. */
val CATEGORIAS = listOf(
    "alimentacion_basica" to "Alimentación básica",
    "transporte" to "Transporte",
    "estudios" to "Estudios",
    "vivienda" to "Vivienda",
    "salud" to "Salud",
    "comida_delivery" to "Comida y delivery",
    "juegos_suscripciones" to "Juegos y suscripciones",
    "salidas" to "Salidas",
    "otros" to "Otros",
)

/** Almacenamiento local en el teléfono (funciona sin internet). */
class Almacen(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("registro_gastos", Context.MODE_PRIVATE)

    fun codigo(): String = prefs.getString("codigo", "") ?: ""
    fun guardarCodigo(c: String) = prefs.edit().putString("codigo", c.trim().uppercase()).apply()

    fun gastos(): List<Gasto> {
        val arr = JSONArray(prefs.getString("gastos", "[]"))
        return (0 until arr.length()).map { Gasto.fromJson(arr.getJSONObject(it)) }
    }

    private fun guardarGastos(lista: List<Gasto>) {
        val arr = JSONArray()
        lista.forEach { arr.put(it.toJson().put("sincronizado", it.sincronizado)) }
        prefs.edit().putString("gastos", arr.toString()).apply()
    }

    fun agregar(g: Gasto) = guardarGastos(gastos() + g)

    fun marcarSincronizados(ids: Set<String>) =
        guardarGastos(gastos().map { if (it.id in ids) it.copy(sincronizado = true) else it })

    fun ingresos(): List<Ingreso> {
        val arr = JSONArray(prefs.getString("ingresos", "[]"))
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Ingreso(
                id = o.getString("id"), codigoParticipante = o.getString("codigo_participante"), fecha = o.getString("fecha"),
                monto = o.optDouble("monto", 0.0), fuente = o.optString("fuente", "Otro"), sincronizado = o.optBoolean("sincronizado", false),
            )
        }
    }

    private fun guardarIngresos(lista: List<Ingreso>) {
        val arr = JSONArray()
        lista.forEach { arr.put(it.toJson().put("sincronizado", it.sincronizado)) }
        prefs.edit().putString("ingresos", arr.toString()).apply()
    }

    fun agregarIngreso(i: Ingreso) = guardarIngresos(ingresos() + i)

    fun marcarIngresosSincronizados(ids: Set<String>) =
        guardarIngresos(ingresos().map { if (it.id in ids) it.copy(sincronizado = true) else it })
}
