package app.bekindrewind

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import app.bekindrewind.feature.gallery.ui.KitGalleryScreen
import app.bekindrewind.ui.theme.Theme
import org.jetbrains.compose.reload.DevelopmentEntryPoint

@Composable
@Preview
@DevelopmentEntryPoint
fun App() {
    Theme {
        KitGalleryScreen()
    }
}
