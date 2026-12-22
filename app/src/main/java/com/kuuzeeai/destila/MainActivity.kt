@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package com.kuuzeeai.destila

import android.content.ClipData
import android.content.Intent
import android.os.Build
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
    val c = LocalContext.current
    val colores = when {
        Build.VERSION.SDK_INT >= 31 -> if (oscuro) dynamicDarkColorScheme(c) else dynamicLightColorScheme(c)
        oscuro -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialExpressiveTheme(colorScheme = colores, motionScheme = MotionScheme.expressive(), content = contenido)
}

@Composable
fun Pantalla(modelo: Modelo) {
    val elegir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(modelo::abrir) }
    val abrir = { elegir.launch(arrayOf("application/pdf", "text/*", "application/xhtml+xml")) }
    BackHandler(modelo.estado != Estado.Inicio) { modelo.reiniciar() }
    Scaffold(topBar = {
        LargeFlexibleTopAppBar(title = { Text("Destila") }, subtitle = { Text("Menos tokens, misma conversación") })
    }) { margen ->
        AnimatedContent(
            targetState = modelo.estado,
            transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.92f)) togetherWith fadeOut() },
            modifier = Modifier.padding(margen).fillMaxSize(),
            label = "estado",
        ) { e ->
            when (e) {
                Estado.Inicio -> Aviso(Icons.Rounded.WaterDrop, "Comparte un PDF, HTML o enlace de Claude", "Elegir archivo", abrir)
                Estado.Cargando -> Box(Modifier.fillMaxSize(), Alignment.Center) { ContainedLoadingIndicator(Modifier.size(96.dp)) }
                is Estado.Error -> Aviso(Icons.Rounded.ErrorOutline, e.mensaje, "Probar otro", abrir)
                is Estado.Listo -> Resultado(e, abrir)
                is Estado.Web -> Enlace(e.url, modelo::pagina)
            }
        }
    }
}

@Composable
private fun Aviso(icono: ImageVector, mensaje: String, boton: String, accion: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Surface(shape = MaterialShapes.Cookie9Sided.toShape(), color = MaterialTheme.colorScheme.primaryContainer) {
            Icon(icono, null, Modifier.padding(40.dp).size(72.dp))
        }
        Spacer(Modifier.height(24.dp))
        Text(mensaje, style = MaterialTheme.typography.titleLargeEmphasized, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Boton(Icons.Rounded.UploadFile, boton, accion)
    }
}

@Composable
private fun Boton(icono: ImageVector, texto: String, accion: () -> Unit) {
    Button(onClick = accion, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Icon(icono, null)
        Spacer(Modifier.width(8.dp))
        Text(texto, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Resultado(r: Estado.Listo, otro: () -> Unit) {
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
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), Arrangement.spacedBy(12.dp)) {
        Card(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.padding(20.dp)) {
                Text("≈ ${"%,d".format(r.texto.length / 4)} tokens",
                    style = MaterialTheme.typography.headlineLargeEmphasized, fontWeight = FontWeight.Bold)
                Text("$nombre · de ${Formatter.formatShortFileSize(c, r.original)} a " +
                    Formatter.formatShortFileSize(c, r.texto.toByteArray().size.toLong()))
            }
        }
        Card(Modifier.fillMaxWidth().weight(1f), shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(
                containerColor = if (isSystemInDarkTheme()) MaterialTheme.colorScheme.surfaceContainer else Color.White,
                contentColor = MaterialTheme.colorScheme.onSurface)) {
            Text(r.texto.take(6000), Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
                style = MaterialTheme.typography.bodyMedium)
        }
        Boton(Icons.Rounded.Share, "Compartir", ::compartir)
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), Arrangement.SpaceEvenly) {
            FilledTonalIconButton(onClick = {
                runCatching {
                    c.getSystemService(android.content.ClipboardManager::class.java)
                        .setPrimaryClip(ClipData.newPlainText(nombre, r.texto))
                }.onFailure { Toast.makeText(c, "Muy largo para copiar", Toast.LENGTH_SHORT).show() }
            }, shapes = IconButtonDefaults.shapes()) { Icon(Icons.Rounded.ContentCopy, "Copiar") }
            FilledTonalIconButton(onClick = { guardar.launch(nombre) }, shapes = IconButtonDefaults.shapes()) {
                Icon(Icons.Rounded.SaveAlt, "Guardar")
            }
            FilledTonalIconButton(onClick = otro, shapes = IconButtonDefaults.shapes()) {
                Icon(Icons.Rounded.UploadFile, "Otro archivo")
            }
        }
    }
}
