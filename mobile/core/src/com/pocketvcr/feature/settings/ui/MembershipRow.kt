package com.pocketvcr.feature.settings.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.membership.GuestLimits
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.designsystem.icons.Icons
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.Icon
import com.pocketvcr.designsystem.kit.text.Tag
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.settings_membership
import com.pocketvcr.resources.settings_membership_guest
import com.pocketvcr.resources.settings_membership_member
import com.pocketvcr.resources.settings_membership_member_undated
import com.pocketvcr.resources.store_guest
import com.pocketvcr.resources.store_member
import com.pocketvcr.ui.copy.label
import com.pocketvcr.ui.copy.memberSinceText
import com.pocketvcr.ui.membership.MembershipCard
import com.pocketvcr.ui.store.StandingTag
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MembershipRow(
  standing: Standing,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val since = standing.memberSince?.memberSinceText()
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clickable(role = Role.Button, onClick = onClick)
        .padding(Theme.spacing.md),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (standing.isMember) MembershipCard(since = since, modifier = Modifier.width(Theme.sizes.cardRow))
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
      Text(Res.string.settings_membership, style = Theme.typography.bodyLarge)
      Text(
        text =
          when {
            !standing.isMember -> {
              stringResource(
                Res.string.settings_membership_guest,
                GuestLimits.ShelfVideos,
                GuestLimits.MaxQuality.label(),
              )
            }
            since != null -> {
              stringResource(Res.string.settings_membership_member, since)
            }
            else -> {
              stringResource(Res.string.settings_membership_member_undated)
            }
          },
        color = Theme.colors.contentMuted,
        style = Theme.typography.caption,
      )
    }
    if (standing.isMember) {
      Tag(Res.string.store_member)
    } else {
      StandingTag(stringResource(Res.string.store_guest))
    }
    Icon(Icons.Chevron, size = Theme.sizes.iconSmall)
  }
}

private class MembershipRowProvider : PreviewParameterProvider<Standing> {
  override val values = sequenceOf(Standing(), previewCardHolder())
}

@Preview(widthDp = PreviewSizes.PhoneWidth)
@Composable
private fun MembershipRowPreview(
  @PreviewParameter(MembershipRowProvider::class) standing: Standing,
) {
  PreviewTheme(fillWindow = false) { MembershipRow(standing = standing, onClick = {}) }
}

@LargeTextPreview
@Composable
private fun MembershipRowLargeTextPreview() {
  PreviewTheme(fillWindow = false) { MembershipRow(standing = Standing(), onClick = {}) }
}
