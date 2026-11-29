package com.pocketvcr.feature.settings.ui.appicon

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.pocketvcr.core.model.appicon.AppIcon
import com.pocketvcr.designsystem.kit.button.Button
import com.pocketvcr.designsystem.kit.button.ButtonVariant
import com.pocketvcr.designsystem.kit.foundation.GroundSurface
import com.pocketvcr.designsystem.kit.layout.safePadding
import com.pocketvcr.designsystem.kit.layout.scrollUnderBars
import com.pocketvcr.designsystem.kit.overlay.Dialog
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarHostState
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarMessage
import com.pocketvcr.designsystem.kit.overlay.snackbar.SnackbarProvider
import com.pocketvcr.designsystem.kit.text.ScreenTitle
import com.pocketvcr.designsystem.kit.text.Text
import com.pocketvcr.designsystem.motion.skipMotion
import com.pocketvcr.designsystem.preview.LargeTextPreview
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.designsystem.preview.WindowPreviews
import com.pocketvcr.designsystem.theme.Ground
import com.pocketvcr.designsystem.theme.Motion
import com.pocketvcr.designsystem.theme.SleeveColor
import com.pocketvcr.designsystem.theme.Theme
import com.pocketvcr.navigation.AppNavigator
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.app_icon_apply
import com.pocketvcr.resources.app_icon_band
import com.pocketvcr.resources.app_icon_body
import com.pocketvcr.resources.app_icon_failed
import com.pocketvcr.resources.app_icon_get_card
import com.pocketvcr.resources.app_icon_title
import com.pocketvcr.resources.app_icon_warning_body
import com.pocketvcr.resources.app_icon_warning_change
import com.pocketvcr.resources.app_icon_warning_keep
import com.pocketvcr.resources.app_icon_warning_shortcut
import com.pocketvcr.resources.app_icon_warning_title
import com.pocketvcr.resources.settings_clear_shelf_running
import com.pocketvcr.ui.locals.LocalTapingSession
import com.pocketvcr.ui.membership.MemberChip
import com.pocketvcr.ui.print.BackButton
import com.pocketvcr.ui.print.BandedCard
import com.pocketvcr.ui.print.ColourBar
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

private const val IconsPerRow = 2

@Composable
internal fun AppIconScreen(
  navigator: AppNavigator,
  model: AppIconModel = metroViewModel(),
) {
  val state by model.collectAsState()
  val snackbars = remember { SnackbarHostState() }

  HandleEvents(model) { event ->
    when (event) {
      AppIconModel.Event.Failed -> snackbars.show(SnackbarMessage(text = getString(Res.string.app_icon_failed)))
    }
  }

  val dispatcher =
    rememberDispatcher<AppIconAction> { action ->
      when (action) {
        AppIconAction.Back -> navigator.back()
        is AppIconAction.Select -> model.select(action.icon)
        AppIconAction.Apply -> model.apply()
        AppIconAction.ConfirmApply -> model.confirmApply()
        AppIconAction.DismissWarning -> model.dismissWarning()
      }
    }

  SnackbarProvider(modifier = Modifier.fillMaxSize(), state = snackbars) {
    AppIconScreen(
      current = state.current,
      checked = state.checked,
      applyShown = state.applyShown,
      // A taping closes with the app too, and it is drawn above this screen.
      applyEnabled = state.applyEnabled && !LocalTapingSession.current.showing,
      busy = state.busy,
      exportRunning = state.exportRunning && !state.selectedLocked,
      locked = state.locked,
      selectedLocked = state.selectedLocked,
      warning = state.warning,
      mayDropHomeShortcut = state.mayDropHomeShortcut,
      dispatcher = dispatcher,
    )
  }
}

@Composable
internal fun AppIconScreen(
  current: AppIcon?,
  checked: AppIcon?,
  applyShown: Boolean,
  applyEnabled: Boolean,
  busy: Boolean,
  exportRunning: Boolean,
  locked: Set<AppIcon>,
  selectedLocked: Boolean,
  warning: AppIcon?,
  mayDropHomeShortcut: Boolean,
  dispatcher: Dispatcher<AppIconAction>,
  modifier: Modifier = Modifier,
) {
  GroundSurface(Ground.Counter, modifier = modifier.fillMaxSize()) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .safePadding(WindowInsetsSides.Horizontal),
    ) {
      Column(
        modifier =
          Modifier
            .weight(1f)
            .scrollUnderBars(
              rememberScrollState(),
              if (applyShown) WindowInsetsSides.Top else WindowInsetsSides.Vertical,
            ).padding(horizontal = Theme.spacing.screenSide)
            .padding(vertical = Theme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
      ) {
        BackButton(onClick = dispatcher.rememberRelay(AppIconAction.Back))
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
          ScreenTitle(Res.string.app_icon_title)
          Text(Res.string.app_icon_body, style = Theme.typography.body)
          ColourBar(Modifier.padding(top = Theme.spacing.xxs))
        }
        // The card provides the paper colours, so the checked tile's ring stays magenta. The end and bottom
        // padding leave room for the card's shadow.
        BandedCard(
          heading = stringResource(Res.string.app_icon_band),
          color = SleeveColor.InkSoft,
          modifier = Modifier.padding(end = Theme.elevation.md, bottom = Theme.elevation.md),
        ) {
          Column(
            modifier = Modifier.padding(horizontal = Theme.spacing.md, vertical = Theme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.xl),
          ) {
            AppIcon.entries.chunked(IconsPerRow).forEach { row ->
              Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Theme.spacing.sleeveGap)) {
                row.forEach { icon ->
                  IconTile(
                    icon = icon,
                    checked = icon == checked,
                    inUse = icon == current,
                    locked = icon in locked,
                    onClick = { dispatcher(AppIconAction.Select(icon)) },
                    modifier = Modifier.weight(1f),
                  )
                }
              }
            }
          }
        }
      }
      val still = skipMotion()
      AnimatedVisibility(
        visible = applyShown,
        enter =
          if (still) {
            EnterTransition.None
          } else {
            slideInVertically(tween(Motion.Base, easing = Motion.EaseOut)) { it } + fadeIn(tween(Motion.Base))
          },
        exit =
          if (still) {
            ExitTransition.None
          } else {
            slideOutVertically(tween(Motion.Base, easing = Motion.EaseIn)) { it } + fadeOut(tween(Motion.Base))
          },
      ) {
        ApplyBar(applyEnabled, busy, exportRunning, selectedLocked, dispatcher)
      }
    }
  }
  ClosesAppDialog(warning != null, mayDropHomeShortcut, dispatcher)
}

@Composable
private fun ApplyBar(
  enabled: Boolean,
  busy: Boolean,
  exportRunning: Boolean,
  selectedLocked: Boolean,
  dispatcher: Dispatcher<AppIconAction>,
) {
  Column(
    modifier =
      Modifier
        .fillMaxWidth()
        .safePadding(WindowInsetsSides.Bottom)
        .padding(horizontal = Theme.spacing.screenSide)
        .padding(bottom = Theme.spacing.md),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    if (exportRunning) {
      Text(Res.string.settings_clear_shelf_running, style = Theme.typography.caption)
    }
    Button(
      text = if (selectedLocked) Res.string.app_icon_get_card else Res.string.app_icon_apply,
      onClick = dispatcher.rememberRelay(AppIconAction.Apply),
      enabled = enabled,
      modifier = Modifier.fillMaxWidth(),
      loading = busy,
      trailing = if (selectedLocked) ({ MemberChip() }) else null,
    )
  }
}

@Composable
private fun ClosesAppDialog(
  visible: Boolean,
  mayDropHomeShortcut: Boolean,
  dispatcher: Dispatcher<AppIconAction>,
) {
  val body = stringResource(Res.string.app_icon_warning_body)
  val shortcut = stringResource(Res.string.app_icon_warning_shortcut)
  Dialog(
    visible = visible,
    onDismiss = dispatcher.rememberRelay(AppIconAction.DismissWarning),
    title = stringResource(Res.string.app_icon_warning_title),
    body = if (mayDropHomeShortcut) "$body $shortcut" else body,
  ) {
    Button(
      text = Res.string.app_icon_warning_keep,
      onClick = dispatcher.rememberRelay(AppIconAction.DismissWarning),
      variant = ButtonVariant.Outline,
    )
    Button(
      text = Res.string.app_icon_warning_change,
      onClick = dispatcher.rememberRelay(AppIconAction.ConfirmApply),
    )
  }
}

private class PreviewAppIcon(
  val current: AppIcon?,
  val selected: AppIcon? = null,
  val exportRunning: Boolean = false,
  val warning: Boolean = false,
  val guest: Boolean = false,
)

private class AppIconProvider : PreviewParameterProvider<PreviewAppIcon> {
  override val values =
    AppIcon.entries.asSequence().map { PreviewAppIcon(current = it) } +
      sequenceOf(
        PreviewAppIcon(current = AppIcon.Rental, selected = AppIcon.Stripes),
        PreviewAppIcon(current = AppIcon.Rental, selected = AppIcon.LateNight, exportRunning = true),
        PreviewAppIcon(current = AppIcon.Rental, selected = AppIcon.StaffPick, warning = true),
        PreviewAppIcon(current = null),
        PreviewAppIcon(current = AppIcon.Rental, guest = true),
        PreviewAppIcon(current = AppIcon.Rental, selected = AppIcon.Stripes, guest = true),
      )
}

@Composable
private fun AppIconScreenOf(preview: PreviewAppIcon) {
  PreviewTheme(Ground.Counter) {
    AppIconScreen(
      current = preview.current,
      checked = preview.selected ?: preview.current,
      applyShown = preview.selected != null,
      applyEnabled = preview.selected != null && !preview.exportRunning,
      busy = false,
      exportRunning = preview.exportRunning,
      locked = if (preview.guest) AppIcon.entries.filterTo(mutableSetOf()) { it != AppIcon.Default } else emptySet(),
      selectedLocked = preview.guest && preview.selected != null,
      warning = preview.selected.takeIf { preview.warning },
      mayDropHomeShortcut = true,
      dispatcher = {},
    )
  }
}

@WindowPreviews
@Composable
private fun AppIconScreenPreview(
  @PreviewParameter(AppIconProvider::class) preview: PreviewAppIcon,
) {
  AppIconScreenOf(preview)
}

@LargeTextPreview
@Composable
private fun AppIconScreenLargeTextPreview() {
  AppIconScreenOf(PreviewAppIcon(current = AppIcon.Rental, selected = AppIcon.LateNight, exportRunning = true))
}
