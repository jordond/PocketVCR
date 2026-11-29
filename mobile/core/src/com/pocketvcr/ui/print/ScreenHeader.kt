package com.pocketvcr.ui.print

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.designsystem.kit.text.ScreenTitle
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_back
import com.pocketvcr.resources.settings_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Keeps the back button's height with [onBack] null, so the title does not move when the button comes and goes.
 */
@Composable
internal fun ScreenHeader(
  title: StringResource,
  onBack: (() -> Unit)?,
  modifier: Modifier = Modifier,
  backLabel: String = stringResource(Res.string.action_back),
  titleStyle: TextStyle = Theme.typography.screenTitle,
) {
  Column(modifier, verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
    Row(
      modifier = Modifier.heightIn(min = Theme.sizes.touchTarget),
      horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (onBack != null) BackButton(onClick = onBack, label = backLabel)
      ScreenTitle(title, style = titleStyle)
    }
    ColourBar()
  }
}

private class PreviewScreenHeader(
  val ground: Ground,
  val back: Boolean = true,
  val titleStyle: @Composable () -> TextStyle = { Theme.typography.screenTitle },
)

private class ScreenHeaderProvider : PreviewParameterProvider<PreviewScreenHeader> {
  override val values =
    sequenceOf(
      PreviewScreenHeader(Ground.Counter),
      PreviewScreenHeader(Ground.Aisle),
      PreviewScreenHeader(Ground.Counter, back = false, titleStyle = { Theme.typography.title }),
      PreviewScreenHeader(Ground.Till),
    )
}

@Composable
private fun ScreenHeaderSample(header: PreviewScreenHeader) {
  ScreenHeader(
    title = Res.string.settings_title,
    onBack = if (header.back) ({}) else null,
    modifier = Modifier.padding(Theme.spacing.md),
    titleStyle = header.titleStyle(),
  )
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun ScreenHeaderPreview(
  @PreviewParameter(ScreenHeaderProvider::class) header: PreviewScreenHeader,
) {
  PreviewTheme(ground = header.ground, fillWindow = false) { ScreenHeaderSample(header) }
}

@LargeTextPreview
@Composable
private fun ScreenHeaderLargeTextPreview() {
  PreviewTheme(ground = Ground.Counter, fillWindow = false) {
    ScreenHeaderSample(PreviewScreenHeader(Ground.Counter))
  }
}
