package com.pocketvcr.feature.settings.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.pocketvcr.core.domain.appicon.AppIcon
import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.core.domain.membership.GuestLimits
import com.pocketvcr.core.domain.membership.RestoreNotice
import com.pocketvcr.core.domain.membership.RestoreState
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.settings.AppSettings
import com.pocketvcr.core.domain.settings.DeckStyle
import com.pocketvcr.core.domain.store.AppUserId
import com.pocketvcr.core.platform.app.StoreListing
import com.pocketvcr.core.platform.files.rememberVideoLibraryPermission
import com.pocketvcr.feature.settings.navigation.LicencesRoute
import com.pocketvcr.feature.settings.ui.appicon.label
import com.pocketvcr.feature.settings.ui.components.ActionRow
import com.pocketvcr.feature.settings.ui.components.Group
import com.pocketvcr.feature.settings.ui.components.StackedRow
import com.pocketvcr.feature.settings.ui.components.SwitchRow
import com.pocketvcr.feature.settings.ui.components.ValueRow
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_back
import com.pocketvcr.resources.picture_wear_fresh
import com.pocketvcr.resources.picture_wear_worn
import com.pocketvcr.resources.restore_done
import com.pocketvcr.resources.settings_app_icon
import com.pocketvcr.resources.settings_auto_play
import com.pocketvcr.resources.settings_auto_rewind
import com.pocketvcr.resources.settings_auto_rewind_note
import com.pocketvcr.resources.settings_choose_videos
import com.pocketvcr.resources.settings_clear_shelf
import com.pocketvcr.resources.settings_clear_shelf_body
import com.pocketvcr.resources.settings_clear_shelf_keep
import com.pocketvcr.resources.settings_clear_shelf_running
import com.pocketvcr.resources.settings_clear_shelf_title
import com.pocketvcr.resources.settings_deck
import com.pocketvcr.resources.settings_deck_sounds
import com.pocketvcr.resources.settings_group_deck
import com.pocketvcr.resources.settings_group_look
import com.pocketvcr.resources.settings_group_new_tapes
import com.pocketvcr.resources.settings_group_store
import com.pocketvcr.resources.settings_group_videos
import com.pocketvcr.resources.settings_membership
import com.pocketvcr.resources.settings_membership_guest
import com.pocketvcr.resources.settings_membership_member
import com.pocketvcr.resources.settings_membership_member_undated
import com.pocketvcr.resources.settings_restore
import com.pocketvcr.resources.settings_tape_speed
import com.pocketvcr.resources.settings_title
import com.pocketvcr.resources.settings_tv_glass
import com.pocketvcr.resources.settings_vibration
import com.pocketvcr.resources.settings_wear
import com.pocketvcr.resources.store_guest
import com.pocketvcr.resources.store_member
import com.pocketvcr.ui.components.ColourBar
import com.pocketvcr.ui.components.MembershipCard
import com.pocketvcr.ui.components.RestoreNoticeDialog
import com.pocketvcr.ui.components.StandingTag
import com.pocketvcr.ui.components.memberSinceText
import com.pocketvcr.ui.components.osd
import com.pocketvcr.ui.components.title
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Dialog
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.Icon
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.ScreenTitle
import com.pocketvcr.ui.kit.SegmentedControl
import com.pocketvcr.ui.kit.Separator
import com.pocketvcr.ui.kit.Slider
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.scrollUnderBars
import com.pocketvcr.ui.kit.snackbar.SnackbarHostState
import com.pocketvcr.ui.kit.snackbar.SnackbarMessage
import com.pocketvcr.ui.kit.snackbar.SnackbarProvider
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.navigation.LocalSplitPane
import com.pocketvcr.ui.navigation.paneSides
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SettingsScreen(model: SettingsModel = metroViewModel()) {
  val navigator = LocalAppNavigator.current
  val state by model.collectAsState()

  val permission = rememberVideoLibraryPermission(model::refreshAccess)

  LifecycleResumeEffect(model) {
    model.refreshAccess()
    model.refreshAppIcon()
    onPauseOrDispose {}
  }

  val snackbars = remember { SnackbarHostState() }
  val effects = rememberSettingsEffects(model, snackbars)
  val dispatcher =
    rememberDispatcher<SettingsAction> { action -> action.perform(model, navigator, permission, effects) }
  val restored = stringResource(Res.string.restore_done)

  HandleEvents(model) { event ->
    when (event) {
      SettingsModel.Event.Restored -> snackbars.show(SnackbarMessage(text = restored))
    }
  }

  SnackbarProvider(modifier = Modifier.fillMaxSize(), state = snackbars) {
    SettingsScreen(
      autoPlay = state.settings.autoPlay,
      autoRewind = state.settings.autoRewind,
      tapeSpeed = state.settings.tapeSpeed,
      wear = state.settings.wear,
      tvGlass = state.settings.tvGlass,
      deckSounds = state.settings.deckSounds,
      vibration = state.settings.vibration,
      deck = state.settings.deckStyle,
      vibrationAvailable = state.vibrationAvailable,
      soundAvailable = state.soundAvailable,
      chooseVideosShown = state.chooseVideosShown,
      clearShelfShown = state.shelfHasTapes,
      exportRunning = state.exportRunning,
      confirmingClear = state.confirmingClear,
      version = state.version?.value,
      internalAvailable = state.internalAvailable,
      appIcon = state.appIcon,
      store = state.store,
      storeListing = state.storeListing,
      supportId = state.supportId,
      crashReports = state.crashReports,
      usageCounts = state.usageCounts,
      licencesShown = LocalSplitPane.current?.detail == LicencesRoute,
      dispatcher = dispatcher,
    )
  }
}

/**
 * On a large window the column stops at the widest a form is and is centred. Beside Licences in a
 * window with two panes it fills its pane, and [licencesShown] marks the row whose pane that is
 *.
 */
@Composable
internal fun SettingsScreen(
  autoPlay: Boolean,
  autoRewind: Boolean,
  tapeSpeed: TapeSpeed,
  wear: Float,
  tvGlass: Boolean,
  deckSounds: Boolean,
  vibration: Boolean,
  deck: DeckStyle,
  vibrationAvailable: Boolean,
  soundAvailable: Boolean,
  chooseVideosShown: Boolean,
  clearShelfShown: Boolean,
  exportRunning: Boolean,
  confirmingClear: Boolean,
  version: String?,
  internalAvailable: Boolean,
  appIcon: AppIcon?,
  store: SettingsModel.StoreRowState?,
  storeListing: StoreListing?,
  supportId: AppUserId?,
  crashReports: Boolean?,
  usageCounts: Boolean?,
  licencesShown: Boolean,
  dispatcher: Dispatcher<SettingsAction>,
  modifier: Modifier = Modifier,
) {
  val alone = LocalSplitPane.current == null
  val widest = if (alone) Theme.sizes.formMaxWidth + Theme.spacing.screenSide * 2 else Dp.Unspecified
  Ground(Ground.Counter, modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .align(Alignment.TopCenter)
          .widthIn(max = widest)
          .scrollUnderBars(rememberScrollState())
          .paneSides()
          .padding(vertical = Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm)) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            icon = Icons.Back,
            contentDescription = stringResource(Res.string.action_back),
            onClick = dispatcher.rememberRelay(SettingsAction.Back),
            elevation = Theme.elevation.sm,
          )
          ScreenTitle(Res.string.settings_title)
        }
        ColourBar()
      }
      if (store != null) {
        Group(Res.string.settings_group_store, SleeveColor.InkSoft, Icons.Card) {
          MembershipRow(store.standing, onClick = dispatcher.rememberRelay(SettingsAction.OpenStore))
          if (!store.standing.isMember) {
            Separator()
            ActionRow(
              label = Res.string.settings_restore,
              onClick = dispatcher.rememberRelay(SettingsAction.Restore),
              enabled = !store.restore.restoring,
            )
          }
        }
      }
      Group(Res.string.settings_group_look, SleeveColor.Orange, Icons.PictureControls) {
        ValueRow(
          label = Res.string.settings_deck,
          value = stringResource(deck.pack.title),
          onClick = { dispatcher(SettingsAction.ShowDeck) },
        )
        if (appIcon != null) {
          Separator()
          ValueRow(
            label = Res.string.settings_app_icon,
            value = stringResource(appIcon.label),
            onClick = { dispatcher(SettingsAction.ShowAppIcon) },
          )
        }
      }
      Group(Res.string.settings_group_deck, SleeveColor.Magenta, Icons.Deck) {
        SwitchRow(
          label = Res.string.settings_auto_play,
          checked = autoPlay,
          onCheckedChange = { dispatcher(SettingsAction.SetAutoPlay(it)) },
        )
        Separator()
        SwitchRow(
          label = Res.string.settings_auto_rewind,
          checked = autoRewind,
          onCheckedChange = { dispatcher(SettingsAction.SetAutoRewind(it)) },
          note = Res.string.settings_auto_rewind_note,
        )
        if (soundAvailable) {
          Separator()
          SwitchRow(
            label = Res.string.settings_deck_sounds,
            checked = deckSounds,
            onCheckedChange = { dispatcher(SettingsAction.SetDeckSounds(it)) },
          )
        }
        if (vibrationAvailable) {
          Separator()
          SwitchRow(
            label = Res.string.settings_vibration,
            checked = vibration,
            onCheckedChange = { dispatcher(SettingsAction.SetVibration(it)) },
          )
        }
      }
      Group(Res.string.settings_group_new_tapes, SleeveColor.Teal, Icons.Cassette) {
        StackedRow(Res.string.settings_tape_speed) {
          SegmentedControl(
            value = tapeSpeed,
            onValueChange = { dispatcher(SettingsAction.SetTapeSpeed(it)) },
            options = TapeSpeed.entries,
            modifier = Modifier.fillMaxWidth(),
            label = { stringResource(it.osd) },
          )
        }
        Separator()
        StackedRow(Res.string.settings_wear) {
          Slider(
            value = wear,
            onValueChange = { dispatcher(SettingsAction.SetWear(it)) },
            modifier = Modifier.fillMaxWidth(),
            contentDescription = stringResource(Res.string.settings_wear),
          )
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(Res.string.picture_wear_fresh, style = Theme.typography.caption)
            Text(Res.string.picture_wear_worn, style = Theme.typography.caption)
          }
        }
        Separator()
        SwitchRow(
          label = Res.string.settings_tv_glass,
          checked = tvGlass,
          onCheckedChange = { dispatcher(SettingsAction.SetTvGlass(it)) },
        )
      }
      if (chooseVideosShown || clearShelfShown) {
        Group(Res.string.settings_group_videos, SleeveColor.Lime, Icons.Video) {
          if (chooseVideosShown) {
            ActionRow(Res.string.settings_choose_videos, onClick = { dispatcher(SettingsAction.ChooseVideos) })
          }
          if (chooseVideosShown && clearShelfShown) Separator()
          if (clearShelfShown) {
            ActionRow(
              label = Res.string.settings_clear_shelf,
              onClick = { dispatcher(SettingsAction.AskToClearShelf) },
              danger = true,
              enabled = !exportRunning,
              note = if (exportRunning) Res.string.settings_clear_shelf_running else null,
            )
          }
        }
      }
      AboutGroup(
        version = version,
        internalAvailable = internalAvailable,
        storeListing = storeListing,
        supportId = supportId,
        crashReports = crashReports,
        usageCounts = usageCounts,
        licencesShown = licencesShown,
        dispatcher = dispatcher,
      )
    }
  }
  ClearShelfDialog(confirmingClear, dispatcher)
  RestoreNoticeDialog(
    notice = store?.restore?.notice,
    onClose = dispatcher.rememberRelay(SettingsAction.DismissRestoreNotice),
    onRetry = dispatcher.rememberRelay(SettingsAction.Restore),
  )
}

/** How the customer stands: a guest's limits, or a member's card and the date on it. It leads to the store. */
@Composable
private fun MembershipRow(
  standing: Standing,
  onClick: () -> Unit,
) {
  val since = standing.memberSince?.memberSinceText()
  Row(
    modifier =
      Modifier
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
                GuestLimits.MaxQuality.heightPx,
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

@Composable
private fun ClearShelfDialog(
  visible: Boolean,
  dispatcher: Dispatcher<SettingsAction>,
) {
  Dialog(
    visible = visible,
    onDismiss = dispatcher.rememberRelay(SettingsAction.KeepShelf),
    title = stringResource(Res.string.settings_clear_shelf_title),
    body = stringResource(Res.string.settings_clear_shelf_body),
  ) {
    Button(
      text = Res.string.settings_clear_shelf_keep,
      onClick = dispatcher.rememberRelay(SettingsAction.KeepShelf),
      variant = ButtonVariant.Outline,
    )
    Button(
      text = Res.string.settings_clear_shelf,
      onClick = dispatcher.rememberRelay(SettingsAction.ConfirmClearShelf),
      variant = ButtonVariant.Danger,
    )
  }
}

private class PreviewSettings(
  val settings: AppSettings = AppSettings(),
  val hardwareAvailable: Boolean = true,
  val chooseVideosShown: Boolean = false,
  val clearShelfShown: Boolean = true,
  val exportRunning: Boolean = false,
  val confirmingClear: Boolean = false,
  val version: String? = "1.0.0",
  val internalAvailable: Boolean = false,
  val appIcon: AppIcon? = AppIcon.Rental,
  val store: SettingsModel.StoreRowState? = SettingsModel.StoreRowState(Standing()),
  val storeListing: StoreListing? = StoreListing.Pending,
  val supportId: AppUserId? = AppUserId("\$RCAnonymousID:7f3c2a91d05e4b6c8a1f9e2d3b4c5a6f"),
  val crashReports: Boolean? = true,
  val usageCounts: Boolean? = true,
)

private class SettingsProvider : PreviewParameterProvider<PreviewSettings> {
  override val values =
    sequenceOf(
      PreviewSettings(),
      PreviewSettings(
        settings =
          AppSettings(
            autoPlay = false,
            autoRewind = false,
            tapeSpeed = TapeSpeed.EP,
            wear = 0.9f,
            tvGlass = false,
          ),
        chooseVideosShown = true,
        exportRunning = true,
      ),
      PreviewSettings(
        hardwareAvailable = false,
        clearShelfShown = false,
        version = null,
        appIcon = null,
        storeListing = null,
        supportId = null,
        crashReports = null,
        usageCounts = null,
      ),
      PreviewSettings(confirmingClear = true),
      PreviewSettings(
        store = SettingsModel.StoreRowState(Standing(hasCard = true, memberSince = LocalDate(2026, 11, 14))),
      ),
      PreviewSettings(
        store = SettingsModel.StoreRowState(Standing(), RestoreState(notice = RestoreNotice.NothingToRestore)),
      ),
      PreviewSettings(store = null),
      PreviewSettings(version = null, internalAvailable = true),
    )
}

@Preview(heightDp = 1200)
@Composable
private fun SettingsScreenPreview(
  @PreviewParameter(SettingsProvider::class) preview: PreviewSettings,
) {
  Theme {
    SettingsScreen(
      autoPlay = preview.settings.autoPlay,
      autoRewind = preview.settings.autoRewind,
      tapeSpeed = preview.settings.tapeSpeed,
      wear = preview.settings.wear,
      tvGlass = preview.settings.tvGlass,
      deckSounds = preview.settings.deckSounds,
      vibration = preview.settings.vibration,
      deck = preview.settings.deckStyle,
      vibrationAvailable = preview.hardwareAvailable,
      soundAvailable = preview.hardwareAvailable,
      chooseVideosShown = preview.chooseVideosShown,
      clearShelfShown = preview.clearShelfShown,
      exportRunning = preview.exportRunning,
      confirmingClear = preview.confirmingClear,
      version = preview.version,
      internalAvailable = preview.internalAvailable,
      appIcon = preview.appIcon,
      store = preview.store,
      storeListing = preview.storeListing,
      supportId = preview.supportId,
      crashReports = preview.crashReports,
      usageCounts = preview.usageCounts,
      licencesShown = false,
      dispatcher = {},
    )
  }
}
