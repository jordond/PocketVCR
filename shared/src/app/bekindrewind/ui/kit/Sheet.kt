package app.bekindrewind.ui.kit

import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import app.bekindrewind.ui.theme.LocalContentColor
import app.bekindrewind.ui.theme.Motion
import app.bekindrewind.ui.theme.Theme
import com.composeunstyled.DragIndication
import com.composeunstyled.Scrim
import com.composeunstyled.Sheet
import com.composeunstyled.SheetDetent
import com.composeunstyled.UnstyledModalBottomSheet
import com.composeunstyled.rememberModalBottomSheetState

@Composable
fun Sheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val state =
        rememberModalBottomSheetState(
            initialDetent = SheetDetent.Hidden,
            animationSpec = tween(Motion.Slow, easing = Motion.EaseOut),
        )
    LaunchedEffect(visible) {
        state.animateTo(if (visible) SheetDetent.FullyExpanded else SheetDetent.Hidden)
    }

    val colors = Theme.colors
    val shape = Theme.shapes.sheet

    UnstyledModalBottomSheet(
        state = state,
        onDismiss = onDismiss,
        overlay = {
            Scrim(
                scrimColor = colors.scrim,
                enter = ScrimDefaults.enter,
                exit = ScrimDefaults.exit,
            )
        },
    ) {
        Sheet(
            modifier =
                modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(colors.surface, shape)
                    .border(Theme.borders.regular, colors.outline, shape),
        ) {
            CompositionLocalProvider(LocalContentColor provides colors.content) {
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(
                                start = Theme.spacing.screenSide,
                                end = Theme.spacing.screenSide,
                                top = Theme.spacing.sm,
                                bottom = Theme.spacing.xl,
                            ),
                ) {
                    DragIndication(
                        Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(bottom = Theme.spacing.md)
                            .size(Theme.sizes.sheetHandleWidth, Theme.borders.bold)
                            .background(colors.outline, Theme.shapes.pill),
                    )
                    content()
                }
            }
        }
    }
}
