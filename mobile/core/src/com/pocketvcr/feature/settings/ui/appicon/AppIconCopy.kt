package com.pocketvcr.feature.settings.ui.appicon

import com.pocketvcr.core.domain.appicon.AppIcon
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.app_icon_blank_tape
import com.pocketvcr.resources.app_icon_blue_screen
import com.pocketvcr.resources.app_icon_late_night
import com.pocketvcr.resources.app_icon_rental
import com.pocketvcr.resources.app_icon_staff_pick
import com.pocketvcr.resources.app_icon_stripes
import org.jetbrains.compose.resources.StringResource

internal val AppIcon.label: StringResource
  get() =
    when (this) {
      AppIcon.Rental -> Res.string.app_icon_rental
      AppIcon.BlankTape -> Res.string.app_icon_blank_tape
      AppIcon.Stripes -> Res.string.app_icon_stripes
      AppIcon.LateNight -> Res.string.app_icon_late_night
      AppIcon.BlueScreen -> Res.string.app_icon_blue_screen
      AppIcon.StaffPick -> Res.string.app_icon_staff_pick
    }
