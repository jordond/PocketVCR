package com.pocketvcr.ui.components

import com.pocketvcr.core.domain.look.TapeSpeed
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.osd_speed_ep
import com.pocketvcr.resources.osd_speed_lp
import com.pocketvcr.resources.osd_speed_sp
import org.jetbrains.compose.resources.StringResource

internal val TapeSpeed.osd: StringResource
  get() =
    when (this) {
      TapeSpeed.SP -> Res.string.osd_speed_sp
      TapeSpeed.LP -> Res.string.osd_speed_lp
      TapeSpeed.EP -> Res.string.osd_speed_ep
    }
