package com.pocketvcr.designsystem.kit.overlay

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.composeunstyled.DialogPanel
import com.composeunstyled.Scrim
import com.composeunstyled.UnstyledDialog
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonSize
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.foundation.ScrimDefaults
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.LocalContentColor
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.designsystem.theme.offsetShadow
import com.pocketvcr.designsystem.window.LocalWindowClass
import com.pocketvcr.designsystem.window.WindowPosture

private const val ArrivalScale = 0.9f

@Composable
internal fun Dialog(
  visible: Boolean,
  onDismiss: () -> Unit,
  title: String,
  modifier: Modifier = Modifier,
  body: String? = null,
  content: (@Composable ColumnScope.() -> Unit)? = null,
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
      modifier =
        Modifier
          .fillMaxSize()
          .underFold()
          .safeDrawingPadding()
          .padding(Theme.spacing.xl),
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
            content?.invoke(this)
            FlowRow(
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
              verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
              itemVerticalAlignment = Alignment.CenterVertically,
              content = { actions() },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun Modifier.underFold(): Modifier {
  val window = LocalWindowClass.current
  val fold = window.fold?.takeIf { window.posture == WindowPosture.Tabletop } ?: return this
  return padding(top = with(LocalDensity.current) { fold.bottom.toDp() })
}

private class PreviewDialog(
  val body: String? = "The video this tape was recorded from is no longer on this device.",
  val title: String = "Throw this tape out?",
  val ground: Ground = Ground.Paper,
)

private class DialogProvider : PreviewParameterProvider<PreviewDialog> {
  override val values =
    sequenceOf(
      PreviewDialog(),
      PreviewDialog(body = null),
      PreviewDialog(
        title = "Throw out Grandma's eightieth birthday party at the lake house?",
        body = "The tape goes for good, with its label and its picture. The videos stay in the photo library.",
      ),
      PreviewDialog(ground = Ground.Night),
      PreviewDialog(ground = Ground.Aisle),
    )
}

@Preview
@Composable
private fun DialogPreview(
  @PreviewParameter(DialogProvider::class) dialog: PreviewDialog,
) {
  PreviewTheme(dialog.ground) {
    Dialog(
      visible = true,
      onDismiss = {},
      title = dialog.title,
      body = dialog.body,
    ) {
      Button(onClick = {}, variant = ButtonVariant.Outline, size = ButtonSize.Small) { Text("Keep it") }
      Button(onClick = {}, variant = ButtonVariant.Danger, size = ButtonSize.Small) { Text("Throw it out") }
    }
  }
}

@LargeTextPreview
@Composable
private fun DialogLargeTextPreview(
  @PreviewParameter(DialogProvider::class) dialog: PreviewDialog,
) = DialogPreview(dialog)
