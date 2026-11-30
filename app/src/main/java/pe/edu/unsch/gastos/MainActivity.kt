@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package pe.edu.unsch.gastos

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val Azul = Color(0xFF13213C)
private val Coral = Color(0xFFF2542D)
private val Amarillo = Color(0xFFFFC145)
private val Verde = Color(0xFF0B7A6D)
private val Crema = Color(0xFFFFF6EC)
private val Gris = Color(0xFF4A5568)

class MainActivity : ComponentActivity() {
    private val imagenCompartida = mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        leerIntent(intent)
        Recordatorio.programar(this)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Azul, secondary = Coral, background = Crema, surface = Color.White)) {
                Surface(modifier = Modifier.fillMaxSize(), color = Crema) { App(imagenCompartida) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        leerIntent(intent)
    }

    private fun leerIntent(i: Intent?) {
        if (i?.action == Intent.ACTION_SEND && i.type?.startsWith("image/") == true) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= 33) {
                i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION") i.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            imagenCompartida.value = uri
        }
    }
}

@Composable
fun App(imagenCompartida: MutableState<Uri?>) {
    val ctx = LocalContext.current
    val almacen = remember { Almacen(ctx) }
    var codigo by remember { mutableStateOf(almacen.codigo()) }
    var pantalla by remember { mutableStateOf("inicio") }
    var imagen by remember { mutableStateOf<Uri?>(null) }
    var version by remember { mutableIntStateOf(0) }

    val permisoNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) permisoNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    LaunchedEffect(imagenCompartida.value, codigo) {
        val u = imagenCompartida.value
        if (u != null && codigo.isNotBlank()) {
            imagen = u; pantalla = "nuevo"; imagenCompartida.value = null
        }
    }

    if (codigo.isBlank()) {
        PantallaInicio { c -> almacen.guardarCodigo(c); codigo = almacen.codigo() }
        return
    }
    when (pantalla) {
        "nuevo" -> {
            BackHandler { pantalla = "inicio" }
            NuevoGasto(imagen, codigo, onGuardar = { g ->
                almacen.agregar(g); version++; pantalla = "inicio"
            }, onCancelar = { pantalla = "inicio" })
        }
        "ingreso" -> {
            BackHandler { pantalla = "inicio" }
            NuevoIngreso(codigo, onGuardar = { i -> almacen.agregarIngreso(i); version++; pantalla = "inicio" }, onCancelar = { pantalla = "inicio" })
        }
        else -> Inicio(almacen, codigo, version, onNuevo = { uri -> imagen = uri; pantalla = "nuevo" },
            onIngreso = { pantalla = "ingreso" }, onCambio = { version++ })
    }
}

@Composable
fun PantallaInicio(onListo: (String) -> Unit) {
    var c by remember { mutableStateOf("") }
    var acepto by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Spacer(Modifier.height(24.dp))
        Text("Registro de gastos", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = Azul)
        Text("Investigación de tesis · Ingeniería de Sistemas · UNSCH", color = Gris)
        Text(
            "Durante ocho semanas registrarás los gastos que hagas con Yape o Plin y, con un toque, cómo te sientes al hacerlos. " +
                "La app no se conecta a tus cuentas, no da consejos ni alertas y solo guarda las capturas que tú elijas. " +
                "Tus datos se identifican con un código y se tratan según la Ley N.° 29733. Puedes retirarte cuando quieras.",
            lineHeight = 22.sp,
        )
        val codigoValido = Regex("^[EP][0-9]{3}$").matches(c.trim().uppercase())
        OutlinedTextField(value = c, onValueChange = { c = it }, label = { Text("Código de participante (ej. E001)") }, singleLine = true,
            isError = c.isNotBlank() && !codigoValido, modifier = Modifier.fillMaxWidth())
        Text("Usa el código anónimo que te dio el investigador (E001…E999; P001…P999 en el piloto). No escribas tu DNI ni tu código universitario.",
            color = Gris, fontSize = 13.sp)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { acepto = !acepto }) {
            Checkbox(checked = acepto, onCheckedChange = { acepto = it })
            Text("Firmé el consentimiento informado y acepto participar.")
        }
        Button(onClick = { onListo(c) }, enabled = acepto && codigoValido, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text("Comenzar", fontSize = 17.sp)
        }
    }
}

@Composable
fun Inicio(almacen: Almacen, codigo: String, version: Int, onNuevo: (Uri?) -> Unit, onIngreso: () -> Unit, onCambio: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var mensaje by remember { mutableStateOf("") }
    val gastos = remember(version) { almacen.gastos() }
    val ingresos = remember(version) { almacen.ingresos() }
    val pendientes = gastos.count { !it.sincronizado } + ingresos.count { !it.sincronizado }
    val elegir = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) onNuevo(uri) }
    LaunchedEffect(version) {
        if (pendientes > 0) {
            val r = withContext(Dispatchers.IO) { Sincronizacion.subir(almacen) }
            if (r.startsWith("Sincronizados")) { mensaje = r; onCambio() }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Mis gastos", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Azul)
            Text(codigo, color = Crema, modifier = Modifier.background(Azul, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Dato("${gastos.size}", "registrados", Modifier.weight(1f))
            Dato("$pendientes", "por enviar", Modifier.weight(1f))
            Dato("${ingresos.size}", "ingresos", Modifier.weight(1f))
        }
        Button(onClick = { elegir.launch("image/*") }, modifier = Modifier.fillMaxWidth().height(56.dp), colors = ButtonDefaults.buttonColors(containerColor = Coral)) {
            Text("Registrar desde captura", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Azul)
        }
        Text("También puedes ir a Yape o Plin, tocar «Compartir» en la constancia y elegir esta app.", color = Gris, fontSize = 13.sp)
        OutlinedButton(onClick = { onNuevo(null) }, modifier = Modifier.fillMaxWidth()) { Text("Registrar a mano") }
        OutlinedButton(onClick = onIngreso, modifier = Modifier.fillMaxWidth()) { Text("Registrar dinero que recibí") }
        Text("No es un gasto: sirve para saber cuántos días pasan desde que recibes dinero hasta que gastas.", color = Gris, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = {
                scope.launch {
                    mensaje = "Sincronizando…"
                    mensaje = withContext(Dispatchers.IO) { Sincronizacion.subir(almacen) }
                    onCambio()
                }
            }, modifier = Modifier.weight(1f)) { Text("Sincronizar") }
            OutlinedButton(onClick = { exportarCsv(ctx, gastos) }, modifier = Modifier.weight(1f)) { Text("Exportar CSV") }
        }
        if (mensaje.isNotBlank()) Text(mensaje, color = Verde, fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(Verde, CircleShape)); Text("  enviado al servidor    ", fontSize = 12.sp, color = Gris)
            Box(Modifier.size(10.dp).background(Amarillo, CircleShape)); Text("  pendiente", fontSize = 12.sp, color = Gris)
        }
        Text("Últimos movimientos", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Azul)
        if (gastos.isEmpty() && ingresos.isEmpty()) Text("Aún no registras gastos.", color = Gris)
        ingresos.takeLast(5).reversed().forEach { i ->
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFE6F4F1)), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Dinero recibido · ${i.fuente}", fontWeight = FontWeight.SemiBold)
                        Text(i.fecha, fontSize = 12.sp, color = Gris)
                    }
                    Text(String.format(Locale.US, "+ S/ %.2f", i.monto), fontWeight = FontWeight.Bold, color = Verde)
                    Spacer(Modifier.size(8.dp))
                    Box(Modifier.size(10.dp).background(if (i.sincronizado) Verde else Amarillo, CircleShape))
                }
            }
        }
        gastos.takeLast(30).reversed().forEach { g ->
            val nombre = CATEGORIAS.firstOrNull { it.first == g.categoria }?.second ?: g.categoria
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (g.comercio.isBlank()) nombre else g.comercio, fontWeight = FontWeight.SemiBold)
                        Text("${g.fechaHora} · $nombre · ${g.medioPago}", fontSize = 12.sp, color = Gris)
                    }
                    Text(String.format(Locale.US, "S/ %.2f", g.monto), fontWeight = FontWeight.Bold)
                    Spacer(Modifier.size(8.dp))
                    Box(Modifier.size(10.dp).background(if (g.sincronizado) Verde else Amarillo, CircleShape))
                }
            }
        }
    }
}

@Composable
fun Dato(valor: String, etiqueta: String, modifier: Modifier = Modifier) {
    Column(modifier.background(Azul, RoundedCornerShape(16.dp)).padding(12.dp)) {
        Text(valor, color = Amarillo, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Text(etiqueta, color = Crema, fontSize = 12.sp)
    }
}

@Composable
fun NuevoGasto(imagen: Uri?, codigo: String, onGuardar: (Gasto) -> Unit, onCancelar: () -> Unit) {
    val ctx = LocalContext.current
    var monto by remember { mutableStateOf("") }
    var fecha by remember { mutableStateOf(ahora()) }
    var comercio by remember { mutableStateOf("") }
    var medio by remember { mutableStateOf("Yape") }
    var categoria by remember { mutableStateOf<String?>(null) }
    var ansiedad by remember { mutableStateOf<Int?>(null) }
    var mejor by remember { mutableStateOf<Boolean?>(null) }
    var estado by remember { mutableStateOf(if (imagen != null) "Leyendo la captura…" else "") }

    LaunchedEffect(imagen) {
        if (imagen != null) {
            try {
                val img = InputImage.fromFilePath(ctx, imagen)
                TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(img)
                    .addOnSuccessListener { r ->
                        val res = LectorCaptura.leer(r.text)
                        res.monto?.let { monto = String.format(Locale.US, "%.2f", it) }
                        res.fechaHora?.let { fecha = it }
                        res.comercio?.let { comercio = it }
                        res.medio?.let { medio = it }
                        estado = if (res.monto != null) "Captura leída. Revisa los datos." else "No se encontró el monto: escríbelo."
                    }
                    .addOnFailureListener { estado = "No se pudo leer la captura: completa los datos." }
            } catch (e: Exception) {
                estado = "No se pudo abrir la imagen: completa los datos."
            }
        }
    }

    val montoValido = monto.replace(',', '.').toDoubleOrNull()?.let { it > 0 } == true
    val completo = montoValido && categoria != null && ansiedad != null && mejor != null

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Nuevo gasto", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Azul)
        if (estado.isNotBlank()) Text(estado, color = Verde, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(monto, { monto = it }, label = { Text("Monto (S/)") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(fecha, { fecha = it }, label = { Text("Fecha y hora (aaaa-mm-dd hh:mm)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(comercio, { comercio = it }, label = { Text("Comercio o destinatario") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text("Medio de pago", fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Yape", "Plin").forEach { m -> FilterChip(selected = medio == m, onClick = { medio = m }, label = { Text(m) }) }
        }
        Text("¿En qué gastaste?", fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CATEGORIAS.forEach { (clave, nombre) ->
                FilterChip(selected = categoria == clave, onClick = { categoria = clave }, label = { Text(nombre) })
            }
        }
        Text("¿Cuánta ansiedad sentías al pagar?", fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            (0..4).forEach { n ->
                val sel = ansiedad == n
                Box(
                    Modifier.size(52.dp).background(if (sel) Coral else Color.White, CircleShape)
                        .border(2.dp, if (sel) Coral else Color(0xFFCBD2DC), CircleShape)
                        .clickable { ansiedad = n },
                    contentAlignment = Alignment.Center,
                ) { Text("$n", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Azul) }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0 = nada", fontSize = 12.sp, color = Gris); Text("4 = mucha", fontSize = 12.sp, color = Gris)
        }
        Text("¿Lo compraste para sentirte mejor?", fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = mejor == true, onClick = { mejor = true }, label = { Text("Sí") })
            FilterChip(selected = mejor == false, onClick = { mejor = false }, label = { Text("No") })
        }
        Button(
            onClick = {
                onGuardar(
                    Gasto(
                        codigoParticipante = codigo,
                        fechaHora = fecha.trim(),
                        monto = monto.replace(',', '.').toDouble(),
                        comercio = comercio.trim(),
                        categoria = categoria!!,
                        medioPago = medio,
                        formaRegistro = if (imagen != null) "OCR" else "manual",
                        nivelAnsiedad = ansiedad!!,
                        paraSentirmeMejor = mejor!!,
                    ),
                )
            },
            enabled = completo,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Verde),
        ) { Text("Guardar", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        OutlinedButton(onClick = onCancelar, modifier = Modifier.fillMaxWidth()) { Text("Cancelar") }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun NuevoIngreso(codigo: String, onGuardar: (Ingreso) -> Unit, onCancelar: () -> Unit) {
    var monto by remember { mutableStateOf("") }
    var fecha by remember { mutableStateOf(ahora()) }
    var fuente by remember { mutableStateOf<String?>(null) }
    val valido = (monto.replace(',', '.').toDoubleOrNull() ?: 0.0) > 0 && fuente != null
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Dinero que recibí", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Azul)
        Text("Registra el dinero que te dan o que ganas (por ejemplo, lo que te envía tu familia cada semana). No es un gasto.", color = Gris)
        OutlinedTextField(monto, { monto = it }, label = { Text("Monto recibido (S/)") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(fecha, { fecha = it }, label = { Text("Fecha y hora (aaaa-mm-dd hh:mm)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Text("¿De dónde viene?", fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Familia", "Trabajo", "Beca", "Otro").forEach { f -> FilterChip(selected = fuente == f, onClick = { fuente = f }, label = { Text(f) }) }
        }
        Button(
            onClick = { onGuardar(Ingreso(codigoParticipante = codigo, fecha = fecha.trim(), monto = monto.replace(',', '.').toDouble(), fuente = fuente!!)) },
            enabled = valido, modifier = Modifier.fillMaxWidth().height(54.dp), colors = ButtonDefaults.buttonColors(containerColor = Verde),
        ) { Text("Guardar ingreso", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        OutlinedButton(onClick = onCancelar, modifier = Modifier.fillMaxWidth()) { Text("Cancelar") }
    }
}

fun exportarCsv(ctx: Context, gastos: List<Gasto>) {
    val dir = File(ctx.cacheDir, "exports").apply { mkdirs() }
    val f = File(dir, "gastos_registrados.csv")
    val sb = StringBuilder("id,codigo_participante,fecha_hora,monto,comercio,comercio_categoria,medio_pago,forma_registro,nivel_ansiedad,para_sentirme_mejor,creado_en\n")
    gastos.forEach { g ->
        val com = g.comercio.replace("\"", "'")
        sb.append("${g.id},${g.codigoParticipante},${g.fechaHora},${g.monto},\"$com\",${g.categoria},${g.medioPago},${g.formaRegistro},${g.nivelAnsiedad},${g.paraSentirmeMejor},${g.creadoEn}\n")
    }
    f.writeText(sb.toString())
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
    val envio = Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    ctx.startActivity(Intent.createChooser(envio, "Exportar gastos").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
