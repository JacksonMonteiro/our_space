package space.jacksonmonteiro.ourspace.common.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Símbolo de casa usado pela marca da tela e pela aba Espaços. */
@Composable
internal fun HomeSymbol(color: Color) {
    Canvas(Modifier.size(24.dp)) {
        val u = size.width / 24f
        val path = Path().apply {
            moveTo(3.5f * u, 10.2f * u)
            lineTo(12f * u, 3.5f * u)
            lineTo(20.5f * u, 10.2f * u)
            lineTo(20.5f * u, 20.2f * u)
            lineTo(14.5f * u, 20.2f * u)
            lineTo(14.5f * u, 14.2f * u)
            lineTo(9.5f * u, 14.2f * u)
            lineTo(9.5f * u, 20.2f * u)
            lineTo(3.5f * u, 20.2f * u)
            close()
        }
        drawPath(path, color, style = Stroke(2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
