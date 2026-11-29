package com.pocketvcr.core.domain.tape.prepare

import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.prepare.CopyRule
import com.pocketvcr.core.model.tape.prepare.PrepareProgress
import com.pocketvcr.core.platform.background.BackgroundCover
import kotlinx.coroutines.flow.Flow

/**
 * Makes one video on a tape ready: downloads it when it is only in iCloud, probes it, copies it whole when [CopyRule]
 * says so, probes the copy before trusting it, and marks the part ready. Runs one video at a time, behind a running
 * export.
 */
internal interface PrepareVideo {
  /**
   * Prepares [part] of [tape] while the flow is collected, ending in [PrepareProgress.Ready] or
   * [PrepareProgress.Failed]. A copy another tape already holds is used as it is. Cancelling the collector cancels the
   * work, leaves no half-made copy and does not mark the part ready. Runs under [cover] when the caller holds one for
   * several videos, and under one of its own when not.
   */
  fun prepare(
    tape: TapeId,
    part: TapePart,
    rule: CopyRule,
    cover: BackgroundCover? = null,
  ): Flow<PrepareProgress>
}
