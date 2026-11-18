package com.pocketvcr.feature.settings.ui.appicon

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.Dp
import com.pocketvcr.core.domain.appicon.AppIcon
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.action_back
import com.pocketvcr.resources.app_icon_apply
import com.pocketvcr.resources.app_icon_band
import com.pocketvcr.resources.app_icon_body
import com.pocketvcr.resources.app_icon_failed
import com.pocketvcr.resources.app_icon_get_card
import com.pocketvcr.resources.app_icon_in_use
import com.pocketvcr.resources.app_icon_title
import com.pocketvcr.resources.app_icon_warning_body
import com.pocketvcr.resources.app_icon_warning_change
import com.pocketvcr.resources.app_icon_warning_keep
import com.pocketvcr.resources.app_icon_warning_shortcut
import com.pocketvcr.resources.app_icon_warning_title
import com.pocketvcr.resources.picture_members_only
import com.pocketvcr.resources.settings_clear_shelf_running
import com.pocketvcr.ui.components.AppIconArt
import com.pocketvcr.ui.components.BandedCard
import com.pocketvcr.ui.components.ColourBar
import com.pocketvcr.ui.components.MemberChip
import com.pocketvcr.ui.icons.Icons
import com.pocketvcr.ui.kit.Button
import com.pocketvcr.ui.kit.ButtonVariant
import com.pocketvcr.ui.kit.Dialog
import com.pocketvcr.ui.kit.Ground
import com.pocketvcr.ui.kit.IconButton
import com.pocketvcr.ui.kit.OutlineOverlay
import com.pocketvcr.ui.kit.ScreenTitle
import com.pocketvcr.ui.kit.Tag
import com.pocketvcr.ui.kit.Text
import com.pocketvcr.ui.kit.pressIntoShadow
import com.pocketvcr.ui.kit.rememberPressProgress
import com.pocketvcr.ui.kit.safePadding
import com.pocketvcr.ui.kit.scrollUnderBars
import com.pocketvcr.ui.kit.snackbar.SnackbarHostState
import com.pocketvcr.ui.kit.snackbar.SnackbarMessage
import com.pocketvcr.ui.kit.snackbar.SnackbarProvider
import com.pocketvcr.ui.locals.LocalAppNavigator
import com.pocketvcr.ui.locals.LocalGate
import com.pocketvcr.ui.locals.LocalMotionFrozen
import com.pocketvcr.ui.locals.LocalReducedMotion
import com.pocketvcr.ui.theme.Ground
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.ShadowCast
import com.pocketvcr.ui.theme.SleeveColor
import com.pocketvcr.ui.theme.Theme
import dev.stateholder.dispatcher.Dispatcher
import dev.stateholder.dispatcher.rememberDispatcher
import dev.stateholder.dispatcher.rememberRelay
import dev.stateholder.extensions.HandleEvents
import dev.stateholder.extensions.collectAsState
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.jetbrains.compose.resources.stringResource

private const val IconsPerRow = 2
private const val InUseTiltDegrees = 6f
private const val TagArrivalScale = 0.6f

@Composable
internal fun AppIconScreen(model: AppIconModel = metroViewModel()) {
  val navigator = LocalAppNavigator.current
  val state by model.collectAsState()
  val snackbars = remember { SnackbarHostState() }
  val failed = stringResource(Res.string.app_icon_failed)

  val openGate = LocalGate.current
  HandleEvents(model) { event ->
    when (event) {
      AppIconModel.Event.Failed -> snackbars.show(SnackbarMessage(text = failed))
      is AppIconModel.Event.OpenGate -> openGate(event.gate)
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
      applyEnabled = state.applyEnabled && !navigator.taping.showing,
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
  Ground(Ground.Counter, modifier = modifier.fillMaxSize()) {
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
        IconButton(
          icon = Icons.Back,
          contentDescription = stringResource(Res.string.action_back),
          onClick = dispatcher.rememberRelay(AppIconAction.Back),
          elevation = Theme.elevation.sm,
        )
        Column(verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs)) {
          ScreenTitle(Res.string.app_icon_title)
          Text(Res.string.app_icon_body, style = Theme.typography.body)
          ColourBar(Modifier.padding(top = Theme.spacing.xxs))
        }
        // The card provides the paper colours, so the ring of the checked tile stays magenta. The
        // end and bottom padding leave room for the card's shadow.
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
      val still = LocalReducedMotion.current || LocalMotionFrozen.current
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
      loading = busy,
      fullWidth = true,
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

/**
 * The checked tile travels onto its shadow and its ring grows out round it. "In use" marks the icon
 * the system shows, which a tap does not move: it pops onto the new icon once the switch is made.
 */
@Composable
private fun IconTile(
  icon: AppIcon,
  checked: Boolean,
  inUse: Boolean,
  locked: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val membersOnly = stringResource(Res.string.picture_members_only)
  val press = rememberPressProgress(interactionSource, latched = checked)
  val shape = Theme.shapes.lg
  val still = LocalReducedMotion.current || LocalMotionFrozen.current
  val ring =
    animateFloatAsState(
      targetValue = if (checked) 1f else 0f,
      animationSpec =
        when {
          still -> snap()
          checked -> Motion.Pop
          else -> tween(Motion.Fast, easing = Motion.EaseIn)
        },
      label = "IconRing",
    )
  Column(
    modifier =
      modifier
        .selectable(
          selected = checked,
          interactionSource = interactionSource,
          indication = null,
          role = Role.RadioButton,
          onClick = onClick,
        ).then(if (locked) Modifier.semantics { stateDescription = membersOnly } else Modifier),
    verticalArrangement = Arrangement.spacedBy(Theme.spacing.sm),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box {
      Box(
        Modifier
          .size(Theme.sizes.appIconTile)
          .pressIntoShadow(
            progress = press,
            elevation = Theme.elevation.md,
            shape = shape,
            shadowColor = Theme.colors.shadow,
            cast = ShadowCast.Diagonal,
          ).ring(ring, shape, Theme.colors.focusRing, Theme.borders.regular, Theme.spacing.xxs)
          .clip(shape),
      ) {
        AppIconArt(icon, Modifier.matchParentSize())
        OutlineOverlay(shape)
      }
      if (locked) {
        MemberChip(Modifier.align(Alignment.TopStart).offset(x = -Theme.spacing.xs, y = -Theme.spacing.xs))
      }
      androidx.compose.animation.AnimatedVisibility(
        visible = inUse,
        modifier = Modifier.align(Alignment.TopEnd).offset(x = Theme.spacing.lg, y = -Theme.spacing.xs),
        enter =
          if (still) {
            EnterTransition.None
          } else {
            scaleIn(Motion.Pop, initialScale = TagArrivalScale) +
              fadeIn(tween(Motion.Fast))
          },
        exit =
          if (still) {
            ExitTransition.None
          } else {
            scaleOut(tween(Motion.Fast), targetScale = TagArrivalScale) +
              fadeOut(tween(Motion.Fast))
          },
      ) {
        Tag(text = Res.string.app_icon_in_use, tiltDegrees = InUseTiltDegrees)
      }
    }
    Text(stringResource(icon.label), style = Theme.typography.cardTitle, textAlign = TextAlign.Center)
  }
}

/**
 * A ring of [width] that grows out of the shape to [gap] outside it as [progress] goes from 0 to 1.
 * [progress] is read while drawing.
 */
private fun Modifier.ring(
  progress: State<Float>,
  shape: Shape,
  color: Color,
  width: Dp,
  gap: Dp,
): Modifier =
  drawBehind {
    val shown = progress.value
    if (shown <= 0f) return@drawBehind
    val out = (gap.toPx() + width.toPx() / 2) * shown
    val around = Size(size.width + 2 * out, size.height + 2 * out)
    translate(-out, -out) {
      drawOutline(
        outline = shape.createOutline(around, layoutDirection, this),
        color = color,
        alpha = shown.coerceIn(0f, 1f),
        style = Stroke(width.toPx()),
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

@Preview(heightDp = 844)
@Composable
private fun AppIconScreenPreview(
  @PreviewParameter(AppIconProvider::class) preview: PreviewAppIcon,
) {
  Theme {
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
