package app.bekindrewind.ui.kit

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import app.bekindrewind.ui.theme.LocalContentColor
import app.bekindrewind.ui.theme.Motion
import app.bekindrewind.ui.theme.Theme
import app.bekindrewind.ui.theme.offsetShadow
import com.composeunstyled.DialogPanel
import com.composeunstyled.Scrim
import com.composeunstyled.UnstyledDialog

private const val ArrivalScale = 0.9f

@Composable
fun Dialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    actions: @Composable RowScope.() -> Unit,
) {
    val colors = Theme.colors
    val shape = Theme.shapes.md

    UnstyledDialog(
        visible = visible,
        onDismissRequest = onDismiss,
        overlay = {
            Scrim(
                scrimColor = colors.scrim,
                enter = ScrimDefaults.enter,
                exit = ScrimDefaults.exit,
            )
        },
    ) {
        Box(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(Theme.spacing.xl),
            contentAlignment = Alignment.Center,
        ) {
            DialogPanel(
                modifier =
                    modifier
                        .widthIn(max = Theme.sizes.dialogMaxWidth)
                        .offsetShadow(Theme.elevation.lg, shape, colors.shadow)
                        .clip(shape)
                        .background(colors.surface, shape)
                        .border(Theme.borders.regular, colors.outline, shape),
                paneTitle = title,
                enter =
                    fadeIn(tween(Motion.Fast)) +
                        scaleIn(animationSpec = Motion.Pop, initialScale = ArrivalScale),
                exit = fadeOut(tween(Motion.Fast)),
            ) {
                CompositionLocalProvider(LocalContentColor provides colors.content) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(Theme.spacing.xl),
                        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
                    ) {
                        Text(title, style = Theme.typography.title)
                        if (body != null) {
                            Text(body, style = Theme.typography.bodyLarge)
                        }
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        top = Theme.spacing.xs,
                                        end = Theme.elevation.sm,
                                        bottom = Theme.elevation.sm,
                                    ),
                            horizontalArrangement =
                                Arrangement.spacedBy(Theme.spacing.sm, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically,
                            content = actions,
                        )
                    }
                }
            }
        }
    }
}
