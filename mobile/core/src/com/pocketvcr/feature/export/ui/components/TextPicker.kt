package com.pocketvcr.feature.export.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.feature.export.ui.TextChoice
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.segment_members_only
import com.pocketvcr.ui.membership.MemberChip
import org.jetbrains.compose.resources.stringResource

/**
 * Draws each on-screen text as an icon over its name, in one row. A choice in [locked] is muted and wears the
 * member's chip: a tap on it goes to [onLockedClick].
 */
@Composable
internal fun TextPicker(
  value: TextChoice,
  onValueChange: (TextChoice) -> Unit,
  options: List<TextChoice>,
  modifier: Modifier = Modifier,
  locked: Set<TextChoice> = emptySet(),
  onLockedClick: (TextChoice) -> Unit = {},
) {
  Row(
    modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    options.forEach { choice ->
      val guarded = choice in locked
      val name = stringResource(choice.label())
      Box(Modifier.weight(1f).fillMaxHeight()) {
        PickCell(
          label = name,
          picked = choice == value,
          onClick = { if (guarded) onLockedClick(choice) else onValueChange(choice) },
          modifier = Modifier.fillMaxSize(),
          muted = guarded,
          said = if (guarded) stringResource(Res.string.segment_members_only, name) else null,
          maxLines = 2,
        ) { content ->
          Icon(choice.icon(), tint = content, size = Theme.sizes.iconSmall)
        }
        if (guarded) MemberChip(Modifier.align(Alignment.TopEnd).padding(Theme.spacing.xxs))
      }
    }
  }
}

private fun TextChoice.icon(): ImageVector =
  when (this) {
    TextChoice.Off -> Icons.TextOff
    TextChoice.PlayAndCounter -> Icons.Play
    TextChoice.DateStamp -> Icons.Date
    TextChoice.Own -> Icons.Rename
  }

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun TextPickerPreview() {
  PreviewTheme(fillWindow = false, ground = Ground.Night) {
    var value by remember { mutableStateOf(TextChoice.PlayAndCounter) }
    TextPicker(
      value = value,
      onValueChange = { value = it },
      options = TextChoice.entries,
      locked = setOf(TextChoice.Own),
    )
  }
}

@LargeTextPreview
@Composable
private fun TextPickerLargeTextPreview() {
  PreviewTheme(ground = Ground.Night) {
    TextPicker(
      value = TextChoice.DateStamp,
      onValueChange = {},
      options = TextChoice.entries,
      modifier = Modifier.padding(Theme.spacing.md),
    )
  }
}
