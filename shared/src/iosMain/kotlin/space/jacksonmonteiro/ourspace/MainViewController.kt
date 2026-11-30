package space.jacksonmonteiro.ourspace

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeUIViewController
import space.jacksonmonteiro.ourspace.common.theme.OurSpaceTheme

/** Mantém o ponto de entrada iOS até receber os adaptadores Firebase dessa plataforma. */
fun MainViewController() = ComposeUIViewController {
    OurSpaceTheme {
        Surface {
            Text("A integração Firebase do OurSpace está disponível no Android.", Modifier.safeDrawingPadding().padding(24.dp))
        }
    }
}
