package app.bekindrewind.feature.settings.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.core.platform.files.rememberVideoLibraryPermission
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.action_back
import app.bekindrewind.resources.picture_wear_fresh
import app.bekindrewind.resources.picture_wear_worn
import app.bekindrewind.resources.settings_auto_play
import app.bekindrewind.resources.settings_auto_rewind
import app.bekindrewind.resources.settings_auto_rewind_note
import app.bekindrewind.resources.settings_choose_videos
import app.bekindrewind.resources.settings_clear_shelf
import app.bekindrewind.resources.settings_clear_shelf_body
import app.bekindrewind.resources.settings_clear_shelf_keep
import app.bekindrewind.resources.settings_clear_shelf_running
import app.bekindrewind.resources.settings_clear_shelf_title
import app.bekindrewind.resources.settings_deck_sounds
import app.bekindrewind.resources.settings_group_about
import app.bekindrewind.resources.settings_group_deck
import app.bekindrewind.resources.settings_group_new_tapes
import app.bekindrewind.resources.settings_group_videos
import app.bekindrewind.resources.settings_licences
import app.bekindrewind.resources.settings_privacy
import app.bekindrewind.resources.settings_privacy_body
import app.bekindrewind.resources.settings_show_intro
import app.bekindrewind.resources.settings_tape_speed
import app.bekindrewind.resources.settings_title
import app.bekindrewind.resources.settings_tv_glass
import app.bekindrewind.resources.settings_version
import app.bekindrewind.resources.settings_vibration
import app.bekindrewind.resources.settings_wear
import app.bekindrewind.ui.components.osd
import app.bekindrewind.ui.icons.Icons
import app.bekindrewind.ui.kit.Button
import app.bekindrewind.ui.kit.ButtonVariant
import app.bekindrewind.ui.kit.Dialog
import app.bekindrewind.ui.kit.Ground
import app.bekindrewind.ui.kit.IconButton
import app.bekindrewind.ui.kit.SegmentedControl
import app.bekindrewind.ui.kit.Separator
import app.bekindrewind.ui.kit.Slider
import app.bekindrewind.ui.kit.Surface
import app.bekindrewind.ui.kit.Switch
import app.bekindrewind.ui.kit.Text
import app.bekindrewind.ui.locals.LocalAppNavigator
import app.bekindrewind.ui.theme.Ground
import app.bekindrewind.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SettingsScreen(model: SettingsModel = metroViewModel()) {
  val navigator = LocalAppNavigator.current
  val state by model.collectAsState()

  val permission = rememberVideoLibraryPermission(model::refreshAccess)

  LifecycleResumeEffect(model) {
    model.refreshAccess()
    onPauseOrDispose {}
  }

  val dispatcher = rememberDispatcher<SettingsAction> { action -> action.perform(model, navigator, permission) }

  SettingsScreen(
    autoPlay = state.settings.autoPlay,
    autoRewind = state.settings.autoRewind,
    tapeSpeed = state.settings.tapeSpeed,
    wear = state.settings.wear,
    tvGlass = state.settings.tvGlass,
    deckSounds = state.settings.deckSounds,
    vibration = state.settings.vibration,
    vibrationAvailable = state.vibrationAvailable,
    soundAvailable = state.soundAvailable,
    chooseVideosShown = state.chooseVideosShown,
    clearShelfShown = state.shelfHasTapes,
    exportRunning = state.exportRunning,
    confirmingClear = state.confirmingClear,
    version = state.version?.value,
    dispatcher = dispatcher,
  )
}

@Composable
internal fun SettingsScreen(
  autoPlay: Boolean,
  autoRewind: Boolean,
  tapeSpeed: TapeSpeed,
  wear: Float,
  tvGlass: Boolean,
  deckSounds: Boolean,
  vibration: Boolean,
  vibrationAvailable: Boolean,
  soundAvailable: Boolean,
  chooseVideosShown: Boolean,
  clearShelfShown: Boolean,
  exportRunning: Boolean,
  confirmingClear: Boolean,
  version: String?,
  dispatcher: Dispatcher<SettingsAction>,
  modifier: Modifier = Modifier,
) {
  Ground(Ground.Paper, modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .verticalScroll(rememberScrollState())
          .safeDrawingPadding()
          .padding(horizontal = Theme.spacing.screenSide, vertical = Theme.spacing.md),
      verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
    ) {
      Row(
        horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          icon = Icons.Back,
          contentDescription = stringResource(Res.string.action_back),
          onClick = dispatcher.rememberRelay(SettingsAction.Back),
        )
        Text(Res.string.settings_title, style = Theme.typography.screenTitle)
      }
      Group(Res.string.settings_group_deck) {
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
      Group(Res.string.settings_group_new_tapes) {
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
        Group(Res.string.settings_group_videos) {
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
      Group(Res.string.settings_group_about) {
        if (version != null) {
          ValueRow(Res.string.settings_version, version)
          Separator()
        }
        ActionRow(Res.string.settings_show_intro, onClick = { dispatcher(SettingsAction.ShowIntro) })
        Separator()
        ActionRow(Res.string.settings_licences, onClick = { dispatcher(SettingsAction.ShowLicences) })
        Separator()
        StackedRow(Res.string.settings_privacy) {
          Text(Res.string.settings_privacy_body, color = Theme.colors.contentMuted, style = Theme.typography.body)
        }
      }
    }
  }
  ClearShelfDialog(confirmingClear, dispatcher)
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

@Composable
private fun ActionRow(
  label: StringResource,
  onClick: () -> Unit,
  danger: Boolean = false,
  enabled: Boolean = true,
  note: StringResource? = null,
) {
  val labelColor =
    when {
      !enabled -> Theme.colors.contentMuted
      danger -> Theme.colors.danger
      else -> Theme.colors.content
    }
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(Theme.spacing.md),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs),
  ) {
    Text(
      label,
      color = labelColor,
      style = Theme.typography.bodyLarge,
    )
    if (note != null) Text(note, color = Theme.colors.contentMuted, style = Theme.typography.caption)
  }
}

@Composable
private fun ValueRow(
  label: StringResource,
  value: String,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(Theme.spacing.md),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(label, modifier = Modifier.weight(1f), style = Theme.typography.bodyLarge)
    Text(value, color = Theme.colors.contentMuted, style = Theme.typography.body)
  }
}

@Composable
private fun Group(
  heading: StringResource,
  rows: @Composable ColumnScope.() -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
    Text(heading, style = Theme.typography.label)
    Surface(Modifier.fillMaxWidth()) {
      Column(content = rows)
    }
  }
}

@Composable
private fun SwitchRow(
  label: StringResource,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  note: StringResource? = null,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(Theme.spacing.md),
    horizontalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Theme.spacing.xxs)) {
      Text(label, style = Theme.typography.bodyLarge)
      if (note != null) Text(note, color = Theme.colors.contentMuted, style = Theme.typography.caption)
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      contentDescription = stringResource(label),
    )
  }
}

/** A row whose control is too wide to sit beside its label. */
@Composable
private fun StackedRow(
  label: StringResource,
  control: @Composable ColumnScope.() -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(Theme.spacing.md),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
  ) {
    Text(label, style = Theme.typography.bodyLarge)
    control()
  }
}
