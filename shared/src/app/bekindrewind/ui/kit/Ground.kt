package app.bekindrewind.ui.kit

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.bekindrewind.ui.theme.Ground
import app.bekindrewind.ui.theme.LocalColors
import app.bekindrewind.ui.theme.LocalContentColor
import app.bekindrewind.ui.theme.LocalGround
import app.bekindrewind.ui.theme.PressFill
import app.bekindrewind.ui.theme.colors

@Composable
fun Ground(
    ground: Ground,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = ground.colors
    CompositionLocalProvider(
        LocalGround provides ground,
        LocalColors provides colors,
        LocalContentColor provides colors.content,
        LocalIndication provides remember(colors) { PressFill(colors.surface) },
    ) {
        Box(modifier = modifier.background(colors.ground), content = content)
    }
}
