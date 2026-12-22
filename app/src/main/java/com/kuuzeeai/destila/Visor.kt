package com.kuuzeeai.destila

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private sealed interface Bloque {
    data class Parrafo(val texto: String) : Bloque
    data class Titulo(val texto: String) : Bloque
    data class Punto(val marca: String, val texto: String) : Bloque
    data class Codigo(val texto: String) : Bloque
}

private val PUNTO = Regex("""^\s*([-*•]|\d+\.)\s+(.*)""")
private val TITULO = Regex("""^#{1,6}\s+(.*)""")
private val MARCA = Regex("""\*\*(.+?)\*\*|`([^`]+)`|\[([^\]]+)]\((https?://[^)\s]+)\)""")

private fun bloques(md: String): List<Bloque> {
    val salida = mutableListOf<Bloque>()
    val parrafo = StringBuilder()
    var codigo: StringBuilder? = null
    fun cerrar() {
        if (parrafo.isNotEmpty()) salida += Bloque.Parrafo(parrafo.toString())
        parrafo.clear()
    }
    for (linea in md.lineSequence()) {
        val c = codigo
        if (linea.trimStart().startsWith("```")) {
            if (c == null) { cerrar(); codigo = StringBuilder() }
            else { salida += Bloque.Codigo(c.toString().trimEnd()); codigo = null }
            continue
        }
        if (c != null) { c.appendLine(linea); continue }
        val punto = PUNTO.find(linea)
        val titulo = TITULO.find(linea)
        when {
            linea.isBlank() -> cerrar()
            titulo != null -> { cerrar(); salida += Bloque.Titulo(titulo.groupValues[1]) }
            punto != null -> {
                cerrar()
                val m = punto.groupValues[1]
                salida += Bloque.Punto(if (m.last() == '.') m else "•", punto.groupValues[2])
            }
            else -> { if (parrafo.isNotEmpty()) parrafo.append('\n'); parrafo.append(linea) }
        }
    }
    codigo?.let { salida += Bloque.Codigo(it.toString().trimEnd()) }
    cerrar()
    return salida
}

private fun AnnotatedString.Builder.enLinea(t: String, azul: SpanStyle) {
    var desde = 0
    for (m in MARCA.findAll(t)) {
        append(t.substring(desde, m.range.first))
        val (negrita, codigo, enlace, url) = m.destructured
        when {
            negrita.isNotEmpty() -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { enLinea(negrita, azul) }
            codigo.isNotEmpty() -> withStyle(azul.copy(fontFamily = FontFamily.Monospace)) { append(codigo) }
            else -> withLink(LinkAnnotation.Url(url, TextLinkStyles(azul.copy(textDecoration = TextDecoration.Underline)))) { append(enlace) }
        }
        desde = m.range.last + 1
    }
    append(t.substring(desde))
}

@Composable
private fun Rico(texto: String, modifier: Modifier = Modifier, estilo: TextStyle = MaterialTheme.typography.bodyLarge) {
    val azul = SpanStyle(color = MaterialTheme.colorScheme.primary)
    Text(remember(texto, azul) { buildAnnotatedString { enLinea(texto, azul) } }, modifier, style = estilo)
}

@Composable
fun Visor(texto: String, crudo: Boolean, copiar: (String) -> Unit, modifier: Modifier = Modifier) {
    val lista = remember(texto, crudo) { if (crudo) listOf(Bloque.Parrafo(texto)).takeIf { texto.length < 4000 } ?: texto.split("\n\n").map { Bloque.Parrafo(it) } else bloques(texto) }
    val mono = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, lineHeight = 20.sp)
    SelectionContainer(modifier) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(lista) { b ->
                if (crudo) Text((b as Bloque.Parrafo).texto, style = mono)
                else when (b) {
                    is Bloque.Parrafo -> Rico(b.texto)
                    is Bloque.Titulo -> Rico(b.texto, estilo = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                    is Bloque.Punto -> Row(Modifier.padding(start = 4.dp)) {
                        Text(b.marca, Modifier.widthIn(min = 20.dp), style = MaterialTheme.typography.bodyLarge)
                        Rico(b.texto)
                    }
                    is Bloque.Codigo -> OutlinedCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Código", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                            IconButton(onClick = { copiar(b.texto) }) { Icon(Fino.Copiar, "Copiar código", Modifier.size(18.dp)) }
                        }
                        Text(b.texto, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), style = mono)
                    }
                }
            }
        }
    }
}
