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
  // Abre los mensajes contraídos antes de copiarlos (un solo clic por botón).
  var mas = /^(Mostrar más|Show more)/, abrio = false;
  Array.prototype.forEach.call(document.querySelectorAll('button, [role="button"], a, span, div, p'), function(y){
    if (y.__abierto || y.children.length > 1 || !mas.test(y.textContent.trim()) || y.textContent.trim().length > 12) return;
    y.__abierto = true; y.click(); abrio = true;
  });
  if (abrio) return salida(false);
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
  function copia(n){
    var x = n.cloneNode(true);
    x.querySelectorAll('.sr-only, time, button, [role="button"]').forEach(function(y){ y.remove(); });
    x.querySelectorAll('*').forEach(function(y){
      var t = y.textContent.trim();
      if (t.length < 60 && /[0-9]:[0-9][0-9] ?[ap][.] ?m[.]/.test(t) && /^(hoy|ayer|[0-9]{1,2} [a-z]{3})/i.test(t)) y.remove();
    });
    var proceso = /^(((Se (usaron|usó|ejecutaron|ejecutó|cargaron))|Ejecutó|Leyó|Usó) .*(herramienta|comando|archivo|memoria|página)|Memoria (actualizada|guardada)|Se buscó en la web|Set up for this session|Termux: |La respuesta de Claude fue interrumpida)/;
    Array.prototype.forEach.call(x.querySelectorAll('*'), function(y){
      var t = y.textContent.trim();
      if (t.length < 200 && proceso.test(t) && !y.closest('li, pre') && (t.slice(-1) !== '.' || t.indexOf('La respuesta') === 0)) y.remove();
    });
    Array.prototype.forEach.call(x.querySelectorAll('*'), function(y){
      if (/^(Mensaje contraído|Mostrar más|Mostrar menos|Show more|Show less)$/.test(y.textContent.trim())) y.remove();
    });
    return x;
  }
  var lote = [];
  Array.prototype.forEach.call(c.children, function(e){
    var m = e.matches('[data-testid="user-message"]') ? e : e.querySelector('[data-testid="user-message"]');
    var yo = !!m;
    var x = copia(yo ? m : e);
    var texto = x.textContent.replace(/hace [0-9]+ [a-zí]+/g, '').replace(/\s+/g, '');
    if (!texto) return;
    lote.push({k: (yo ? 'u' : 'c') + texto.slice(0, 200),
      h: '<div><p>' + (yo ? 'Tú:' : 'Claude:') + '</p>' + x.innerHTML + '</div>', n: texto.length});
  });
  // Cada mensaje entra una sola vez, aunque la página lo vuelva a pintar.
  var a = st.t;
  function igual(p, q){
    if (p.k === q.k) return true;
    var m = Math.min(p.k.length, q.k.length);
    return m > 20 && p.k.slice(0, m) === q.k.slice(0, m);
  }
  function buscar(q, desde){
    for (var i = desde; i < a.length; i++) if (igual(a[i], q)) return i;
    return -1;
  }
  var pos = -1, antes = [];
  lote.forEach(function(q){
    var i = buscar(q, pos + 1);
    if (i >= 0) {
      if (antes.length) { Array.prototype.splice.apply(a, [i, 0].concat(antes)); i += antes.length; antes = []; }
      if (q.n >= a[i].n) a[i] = q;
      pos = i;
    } else if (pos >= 0) a.splice(++pos, 0, q);
    else antes.push(q);
  });
  st.t = a.concat(antes);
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
