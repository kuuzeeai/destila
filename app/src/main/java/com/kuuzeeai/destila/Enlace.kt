package com.kuuzeeai.destila

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import org.json.JSONTokener

val ENLACE = Regex("https://claude\\.ai/share/[A-Za-z0-9-]+")

// Devuelve los mensajes como HTML; con todo=true, la página entera.
private fun guion(todo: Boolean) = """
(function(todo){
  var m = document.querySelectorAll('[data-testid="user-message"], .font-claude-response, .font-claude-message');
  var h = '';
  m.forEach(function(e){
    if (e.parentElement.closest('.font-claude-response, .font-claude-message')) return;
    var yo = e.getAttribute('data-testid') === 'user-message';
    h += '<div><h3>' + (yo ? 'Tú' : 'Claude') + '</h3>' + e.innerHTML + '</div>';
  });
  if (!h && todo) { var p = document.querySelector('main') || document.body; h = '<div>' + p.innerHTML + '</div>'; }
  return h;
})($todo)
""".trimIndent()

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun Enlace(url: String, listo: (String) -> Unit) {
    var web by remember { mutableStateOf<WebView?>(null) }
    var hecho by remember(url) { mutableStateOf(false) }
    fun leer(todo: Boolean, alLeer: (String) -> Unit) {
        web?.evaluateJavascript(guion(todo)) { r ->
            alLeer(runCatching { JSONTokener(r).nextValue() as String }.getOrDefault(""))
        }
    }
    fun entregar(html: String) {
        if (!hecho && html.isNotEmpty()) { hecho = true; listo(html) }
    }
    // Termina solo cuando los mensajes dejan de cambiar durante 3 s.
    LaunchedEffect(url) {
        var antes = ""
        var iguales = 0
        while (!hecho) {
            delay(1000)
            leer(false) { h ->
                iguales = if (h.isNotEmpty() && h == antes) iguales + 1 else 0
                antes = h
                if (iguales >= 3) entregar(h)
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        LinearWavyProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
        AndroidView(
            factory = { c ->
                WebView(c).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(v: WebView, p: WebResourceRequest) =
                            p.isForMainFrame && (p.url.scheme != "https" || p.url.host != "claude.ai")
                    }
                    loadUrl(url)
                    web = this
                }
            },
            modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp),
            onRelease = { web = null; it.destroy() },
        )
        Button(onClick = { leer(true, ::entregar) }, shapes = ButtonDefaults.shapes(),
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp).heightIn(min = 56.dp)) {
            Text("Convertir ahora")
        }
    }
}
