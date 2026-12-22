package com.kuuzeeai.destila

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

// Iconos de trazo fino.
private fun fino(d: String) = ImageVector.Builder("fino", 24.dp, 24.dp, 24f, 24f).addPath(
    addPathNodes(d), stroke = SolidColor(Color.Black), strokeLineWidth = 1.4f,
    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
).build()

object Fino {
    val Compartir = fino("M15.5 5.5a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0 M3.5 12a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0 M15.5 18.5a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0 M8.2 10.8L15.8 6.7 M8.2 13.2L15.8 17.3")
    val Copiar = fino("M9 8h9a1 1 0 0 1 1 1v11a1 1 0 0 1 -1 1h-9a1 1 0 0 1 -1 -1v-11a1 1 0 0 1 1 -1z M16 5v-1a1 1 0 0 0 -1 -1h-9a1 1 0 0 0 -1 1v12")
    val Guardar = fino("M12 4v11 M7.5 10.5L12 15l4.5 -4.5 M4 16v3a1 1 0 0 0 1 1h14a1 1 0 0 0 1 -1v-3")
    val Archivo = fino("M14 3H7a1 1 0 0 0 -1 1v16a1 1 0 0 0 1 1h10a1 1 0 0 0 1 -1V7z M14 3v4h4 M12 17v-6 M9.5 13.5L12 11l2.5 2.5")
    val Gota = fino("M12 3C12 3 6 9.8 6 14a6 6 0 0 0 12 0C18 9.8 12 3 12 3z")
    val Error = fino("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0 M12 7.5v5.5 M12 16.5v0.1")
    val Cerrar = fino("M6 6l12 12 M18 6L6 18")
    val Codigo = fino("M8 7l-5 5l5 5 M16 7l5 5l-5 5")
    val Mas = fino("M12 5v0.1 M12 12v0.1 M12 19v0.1")
}
