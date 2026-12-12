package com.pocketvcr.feature.library.ui.grid

import com.pocketvcr.core.model.tape.add.LeftOffFacts
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.ProbeOutcome
import kotlin.time.Instant

/**
 * Reads what the preview sheet shows of a pick. [probe] and [shotAt] give null when they cannot
 * tell, and [facts] serves a pick only in iCloud, which is not probed.
 */
internal class PreviewReaders(
  val inCloud: suspend (VideoRef) -> Boolean,
  val probe: suspend (VideoRef) -> ProbeOutcome?,
  val shotAt: suspend (VideoRef) -> Instant?,
  val facts: suspend (VideoRef) -> LeftOffFacts,
)
