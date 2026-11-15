package com.pocketvcr.feature.gallery.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StandingOverride
import com.pocketvcr.core.domain.store.Ownership
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.gallery_standing
import com.pocketvcr.resources.gallery_standing_guest
import com.pocketvcr.resources.gallery_standing_member
import com.pocketvcr.resources.gallery_standing_owner
import com.pocketvcr.resources.gallery_standing_stored
import com.pocketvcr.ui.kit.SegmentedControl
import com.pocketvcr.ui.theme.Theme
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

private enum class StandingChoice { Stored, Guest, Member, Owner }

/**
 * The development switch that makes this build a member or a guest without a store. It is
 * absent from a release build, where the override does nothing.
 */
@Composable
internal fun StandingSwitch(
  override: StandingOverride,
  today: () -> LocalDate,
  modifier: Modifier = Modifier,
) {
  if (!override.available) return
  val forced by override.standing.collectAsState()
  val choice =
    forced.let {
      when {
        it == null -> StandingChoice.Stored
        it.ownership.ownsTheStore -> StandingChoice.Owner
        it.isMember -> StandingChoice.Member
        else -> StandingChoice.Guest
      }
    }
  SampleGroup(Res.string.gallery_standing) {
    SegmentedControl(
      value = choice,
      onValueChange = {
        override.set(
          when (it) {
            StandingChoice.Stored -> null
            StandingChoice.Guest -> Standing()
            StandingChoice.Member -> Standing(hasCard = true, memberSince = today())
            StandingChoice.Owner -> Standing(memberSince = today(), ownership = Ownership(ownsTheStore = true))
          },
        )
      },
      options = StandingChoice.entries,
      modifier = modifier.fillMaxWidth().padding(end = Theme.elevation.sm),
      label = {
        stringResource(
          when (it) {
            StandingChoice.Stored -> Res.string.gallery_standing_stored
            StandingChoice.Guest -> Res.string.gallery_standing_guest
            StandingChoice.Member -> Res.string.gallery_standing_member
            StandingChoice.Owner -> Res.string.gallery_standing_owner
          },
        )
      },
    )
  }
}
