package pe.edu.unsch.gastos

import java.util.Calendar
import java.util.Locale

/**
 * Interpreta el texto que el OCR (Google ML Kit) lee de una captura de Yape o Plin.
 * Extrae el monto, la fecha y hora, el comercio o destinatario y el medio de pago.
 * El estudiante siempre puede corregir lo que se leyó.
 */
object LectorCaptura {

    data class Resultado(val monto: Double?, val fechaHora: String?, val comercio: String?, val medio: String?)

    private val meses = mapOf(
        "ene" to 1, "feb" to 2, "mar" to 3, "abr" to 4, "may" to 5, "jun" to 6,
        "jul" to 7, "ago" to 8, "set" to 9, "sep" to 9, "oct" to 10, "nov" to 11, "dic" to 12,
    )

    private val ignorar = listOf(
        "yape", "plin", "s/", "operaci", "pago", "exitoso", "enviaste", "destino", "fecha", "hora",
        "compartir", "comprobante", "nro", "código", "codigo", "seguridad", "monto", "celular",
        "banco", "bcp", "interbank", "bbva", "scotiabank", "inicio", "constancia", "datos de la transacci",
        "listo", "volver", "descargar", "transferencia", "cuenta", "mensaje", "¡",
    )

    fun leer(texto: String): Resultado {
        val bajo = texto.lowercase(Locale.ROOT)

        val monto = Regex("""s/\.?\s*([0-9]{1,5}(?:[.,][0-9]{1,2})?)""").find(bajo)
            ?.groupValues?.get(1)?.replace(',', '.')?.toDoubleOrNull()

        val medio = when {
            "plin" in bajo -> "Plin"
            "yape" in bajo -> "Yape"
            else -> null
        }

        var fechaHora: String? = null
        val f = Regex("""(\d{1,2})\s*(?:de\s*)?(ene|feb|mar|abr|may|jun|jul|ago|set|sep|oct|nov|dic)[a-z]*\.?\s*(?:de\s*)?(\d{4})""").find(bajo)
        val h = Regex("""(\d{1,2}):(\d{2})\s*(a\.?\s?m\.?|p\.?\s?m\.?)?""").find(bajo)
        if (f != null) {
            val dia = f.groupValues[1].toInt()
            val mes = meses[f.groupValues[2]] ?: 1
            val anio = f.groupValues[3].toInt()
            var hora = 12
            var min = 0
            if (h != null) {
                hora = h.groupValues[1].toInt()
                min = h.groupValues[2].toInt()
                val ampm = h.groupValues[3].replace(".", "").replace(" ", "")
                if (ampm.startsWith("p") && hora < 12) hora += 12
                if (ampm.startsWith("a") && hora == 12) hora = 0
            }
            fechaHora = String.format(Locale.US, "%04d-%02d-%02d %02d:%02d", anio, mes, dia, hora, min)
        } else if (h != null) {
            val c = Calendar.getInstance()
            var hora = h.groupValues[1].toInt()
            val ampm = h.groupValues[3].replace(".", "").replace(" ", "")
            if (ampm.startsWith("p") && hora < 12) hora += 12
            if (ampm.startsWith("a") && hora == 12) hora = 0
            fechaHora = String.format(
                Locale.US, "%04d-%02d-%02d %02d:%s",
                c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH), hora, h.groupValues[2],
            )
        }

        val lineas = texto.lines().map { it.trim() }
        val iMonto = lineas.indexOfFirst { it.lowercase(Locale.ROOT).contains("s/") }
        val candidatas = lineas.withIndex().filter { (_, l) ->
            val b = l.lowercase(Locale.ROOT)
            l.length in 3..40 && l.count { it.isLetter() } >= 3 && ignorar.none { b.contains(it) } &&
                !Regex("""\d{1,2}:\d{2}""").containsMatchIn(b)
        }
        val comercio = (candidatas.firstOrNull { it.index > iMonto } ?: candidatas.firstOrNull())?.value

        return Resultado(monto, fechaHora, comercio, medio)
    }
}
