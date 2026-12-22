package com.kuuzeeai.destila

import android.annotation.SuppressLint
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import org.json.JSONObject
import org.json.JSONTokener

val ENLACE = Regex("https://claude\\.ai/share/[A-Za-z0-9-]+")

// Junta los turnos (tuyos y de Claude) mientras baja por la página.
// Devuelve JSON {fin, n, html}. No depende de las clases de las respuestas.
private val GUION = """
(function(){
  var st = window.__destila || (window.__destila = {t: [], arriba: false});
  function salida(fin){
    return JSON.stringify({fin: fin, n: st.t.length, html: st.t.map(function(x){ return x.h; }).join('')});
  }
  var u = document.querySelectorAll('[data-testid="user-message"]');
  if (!u.length) return salida(false);
  var c = u[0].parentElement;
  if (u.length > 1) {
    while (c && !c.contains(u[u.length - 1])) c = c.parentElement;
  } else {
    var n = u[0];
    while (c && c !== document.body && !Array.prototype.some.call(c.children, function(h){
      return h !== n && h.textContent.trim().length > 0; })) { n = c; c = c.parentElement; }
  }
  if (!c) return salida(false);
  var s = c;
  while (s && !(s.scrollHeight > s.clientHeight + 10 && /auto|scroll/.test(getComputedStyle(s).overflowY))) s = s.parentElement;
  s = s || document.scrollingElement;
  if (!st.arriba) { s.scrollTop = 0; st.arriba = true; return salida(false); }
  var lote = [];
  function limpio(n){
    var x = n.cloneNode(true);
    x.querySelectorAll('.sr-only, time, button, [role="button"]').forEach(function(y){ y.remove(); });
    x.querySelectorAll('*').forEach(function(y){
      var t = y.textContent.trim();
      if (t.length < 60 && /[0-9]:[0-9][0-9] ?[ap][.] ?m[.]/.test(t) && /^(hoy|ayer|[0-9]{1,2} [a-z]{3})/i.test(t)) y.remove();
    });
    return x.innerHTML;
  }
  Array.prototype.forEach.call(c.children, function(e){
    var texto = e.textContent.trim();
    if (!texto) return;
    var m = e.matches('[data-testid="user-message"]') ? e : e.querySelector('[data-testid="user-message"]');
    var yo = !!m;
    lote.push({k: (yo ? 'u' : 'c') + texto.slice(0, 120),
      h: '<div><p>' + (yo ? 'Tú:' : 'Claude:') + '</p>' + limpio(yo ? m : e) + '</div>'});
  });
  var a = st.t;
  function igual(i, j, k){ for (var x = 0; x < k; x++) if (a[i + x].k !== lote[j + x].k) return false; return true; }
  var dentro = false;
  for (var i = 0; i + lote.length <= a.length && !dentro; i++) dentro = igual(i, 0, lote.length);
  if (!dentro) {
    if (a.length && lote.length >= a.length && a[0].k === lote[0].k) st.t = lote;
    else {
      var k = Math.min(a.length, lote.length);
      while (k > 0 && !igual(a.length - k, 0, k)) k--;
      st.t = a.concat(lote.slice(k));
    }
  }
  var fin = s.scrollTop + s.clientHeight >= s.scrollHeight - 5;
  s.scrollTop += Math.max(200, s.clientHeight * 0.7);
  return salida(fin);
})()
""".trimIndent()

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun Enlace(url: String, listo: (String) -> Unit) {
    var web by remember { mutableStateOf<WebView?>(null) }
    var hecho by remember(url) { mutableStateOf(false) }
    var ultimo by remember(url) { mutableStateOf("") }
    var verPagina by remember(url) { mutableStateOf(false) }
    var mensajes by remember(url) { mutableStateOf(0) }
    LaunchedEffect(url) { delay(10_000); if (mensajes == 0) verPagina = true }
    fun entregar(html: String) {
        if (!hecho && html.isNotEmpty()) { hecho = true; listo(html) }
    }
    // Termina cuando llegó al final y no aparece nada nuevo durante 3 s.
    LaunchedEffect(url) {
        var iguales = 0
        while (!hecho) {
            delay(700)
            web?.evaluateJavascript(GUION) { r ->
                val o = runCatching { JSONObject(JSONTokener(r).nextValue() as String) }.getOrNull()
                    ?: return@evaluateJavascript
                val html = o.optString("html")
                iguales = if (o.optBoolean("fin") && html.isNotEmpty() && html == ultimo) iguales + 1 else 0
                ultimo = html
                mensajes = o.optInt("n")
                if (mensajes > 0) verPagina = false
                if (iguales >= 4) entregar(html)
            }
        }
    }
    Box(Modifier.fillMaxSize()) {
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
            modifier = Modifier.fillMaxSize(),
            onRelease = { web = null; it.destroy() },
        )
        if (!verPagina) Surface(Modifier.fillMaxSize()) {
            Leyendo(if (mensajes == 0) "Abriendo conversación…" else "Leyendo conversación · $mensajes mensajes") {
                if (ultimo.isNotEmpty()) FilledTonalButton(onClick = { entregar(ultimo) }) { Text("Convertir ahora") }
            }
        }
    }
}
