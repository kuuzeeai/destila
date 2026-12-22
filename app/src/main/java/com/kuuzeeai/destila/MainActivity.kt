@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuuzeeai.destila

import android.content.ClipData
import android.content.Intent
import android.os.Bundle
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File

class MainActivity : ComponentActivity() {
    private val modelo: Modelo by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) modelo.recibir(intent)
        if (android.os.Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 0)
        setContent { Tema { Pantalla(modelo) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        modelo.recibir(intent)
    }
}

@Composable
fun Tema(contenido: @Composable () -> Unit) {
    val oscuro = isSystemInDarkTheme()
    val fondo = if (oscuro) Color(0xFF1A1A1A) else Color.White
    val letra = if (oscuro) Color(0xFFECECEC) else Color(0xFF1B1B1B)
    val gris = if (oscuro) Color(0xFF262626) else Color(0xFFF3F5F8)
    val azul = if (oscuro) Color(0xFFA8CBFF) else Color(0xFF2F6FB5)
    val suave = if (oscuro) Color(0xFF1E3A5F) else Color(0xFFE3EFFF)
    val sobreSuave = if (oscuro) Color(0xFFD6E8FF) else Color(0xFF0B2545)
    val colores = (if (oscuro) darkColorScheme() else lightColorScheme()).copy(
        primary = azul, onPrimary = if (oscuro) Color(0xFF0B2545) else Color.White,
        primaryContainer = suave, onPrimaryContainer = sobreSuave,
        secondaryContainer = suave, onSecondaryContainer = sobreSuave,
        background = fondo, onBackground = letra, surface = fondo, onSurface = letra,
        surfaceVariant = gris, onSurfaceVariant = if (oscuro) Color(0xFFB4B4B4) else Color(0xFF5F6670),
        surfaceContainerLowest = fondo, surfaceContainerLow = gris, surfaceContainer = gris,
        surfaceContainerHigh = gris, surfaceContainerHighest = gris,
        outline = Color(0xFF8A919C), outlineVariant = if (oscuro) Color(0xFF3A3A3A) else Color(0xFFDDE1E7),
    )
    MaterialExpressiveTheme(colorScheme = colores, motionScheme = MotionScheme.expressive(), content = contenido)
}

@Composable
fun Pantalla(modelo: Modelo) {
    val elegir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(modelo::abrir) }
    val abrir = { elegir.launch(arrayOf("application/pdf", "text/*", "application/xhtml+xml")) }
    BackHandler(modelo.estado != Estado.Inicio) { modelo.reiniciar() }
    val estado = modelo.estado
    if (estado is Estado.Listo) {
        Resultado(estado, abrir, modelo::reiniciar)
        return
    }
    Scaffold { margen ->
        AnimatedContent(
            targetState = modelo.estado,
            transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.92f)) togetherWith fadeOut() },
            modifier = Modifier.padding(margen).fillMaxSize(),
            label = "estado",
        ) { e ->
            when (e) {
                Estado.Inicio -> Aviso(Fino.Gota, "Comparte un PDF, HTML o enlace de Claude", "Elegir archivo", abrir)
                Estado.Cargando -> Leyendo("Convirtiendo…")
                is Estado.Error -> Aviso(Fino.Error, e.mensaje, "Probar otro", abrir)
                is Estado.Listo -> Unit
                is Estado.Web -> Enlace(e.url, modelo::pagina)
            }
        }
    }
}

@Composable
private fun Aviso(icono: ImageVector, mensaje: String, boton: String, accion: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
            Icon(icono, null, Modifier.padding(28.dp).size(48.dp), tint = MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(24.dp))
        Text(mensaje, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Boton(Fino.Archivo, boton, accion)
    }
}

@Composable
private fun Boton(icono: ImageVector, texto: String, accion: () -> Unit) {
    Button(onClick = accion, shapes = ButtonDefaults.shapes(),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary), modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Icon(icono, null)
        Spacer(Modifier.width(8.dp))
        Text(texto, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Resultado(original: Estado.Listo, otro: () -> Unit, cerrar: () -> Unit) {
    var compacto by rememberSaveable { mutableStateOf(false) }
    val corto = remember(original.texto) { Nativo.compactar(original.texto.toByteArray()) }
    val r = if (compacto) original.copy(texto = corto) else original
    val menos = if (original.texto.isEmpty()) 0 else 100 - corto.length * 100 / original.texto.length
    val c = LocalContext.current
    val nombre = r.nombre.replace(Regex("[^\\p{L}\\p{N} _-]"), "_").take(60).ifBlank { "conversacion" } + ".md"
    val guardar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        if (uri != null) {
            val ok = runCatching { c.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(r.texto.toByteArray()) } }.isSuccess
            Toast.makeText(c, if (ok) "Guardado" else "No se pudo guardar", Toast.LENGTH_SHORT).show()
        }
    }
    fun compartir() {
        val archivo = File(c.cacheDir, "md").apply { deleteRecursively(); mkdirs() }.resolve(nombre)
        archivo.writeText(r.texto)
        val uri = FileProvider.getUriForFile(c, "${c.packageName}.archivos", archivo)
        val envio = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        envio.clipData = ClipData.newRawUri(nombre, uri)
        c.startActivity(Intent.createChooser(envio, "Compartir"))
    }
    var crudo by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    fun copiar(t: String) {
        runCatching {
            c.getSystemService(android.content.ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText(nombre, t))
        }.onFailure { Toast.makeText(c, "Muy largo para copiar", Toast.LENGTH_SHORT).show() }
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).statusBarsPadding()) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = cerrar) { Icon(Fino.Cerrar, "Cerrar") }
                    Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(nombre, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                        Text("≈ ${"%,d".format(r.texto.length / 4)} tokens · ${Formatter.formatShortFileSize(c, r.original)} → " +
                            Formatter.formatShortFileSize(c, r.texto.toByteArray().size.toLong()),
                            style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    IconToggleButton(checked = crudo, onCheckedChange = { crudo = it }) { Icon(Fino.Codigo, "Ver texto crudo") }
                    IconButton(onClick = { copiar(r.texto) }) { Icon(Fino.Copiar, "Copiar") }
                    IconButton(onClick = { guardar.launch(nombre) }) { Icon(Fino.Guardar, "Guardar") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Fino.Mas, "Más") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = MaterialTheme.shapes.extraLarge,
                            containerColor = MaterialTheme.colorScheme.surface, shadowElevation = 6.dp,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
                            DropdownMenuItem(text = { Text("Compartir") }, leadingIcon = { Icon(Fino.Compartir, null, tint = MaterialTheme.colorScheme.primary) },
                                onClick = { menu = false; compartir() })
                            DropdownMenuItem(text = { Text(if (compacto) "Quitar compactado" else "Compactar (−$menos %)") },
                                leadingIcon = { Icon(Fino.Gota, null, tint = MaterialTheme.colorScheme.primary) }, onClick = { menu = false; compacto = !compacto })
                            DropdownMenuItem(text = { Text("Otro archivo") }, leadingIcon = { Icon(Fino.Archivo, null, tint = MaterialTheme.colorScheme.primary) },
                                onClick = { menu = false; otro() })
                        }
                    }
                }
                Visor(r.texto, crudo, ::copiar, Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun Leyendo(mensaje: String, extra: @Composable ColumnScope.() -> Unit = {}) {
    Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        ContainedLoadingIndicator(Modifier.size(96.dp))
        Spacer(Modifier.height(24.dp))
        Text(mensaje, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        extra()
    }
}
