package app.bekindrewind.ui.components

import app.bekindrewind.core.domain.look.TapeSpeed
import app.bekindrewind.resources.Res
import app.bekindrewind.resources.osd_speed_ep
import app.bekindrewind.resources.osd_speed_lp
import app.bekindrewind.resources.osd_speed_sp
import org.jetbrains.compose.resources.StringResource

internal val TapeSpeed.osd: StringResource
  get() =
    when (this) {
      TapeSpeed.SP -> Res.string.osd_speed_sp
      TapeSpeed.LP -> Res.string.osd_speed_lp
      TapeSpeed.EP -> Res.string.osd_speed_ep
    }
