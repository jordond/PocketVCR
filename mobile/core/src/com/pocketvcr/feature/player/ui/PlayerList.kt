package com.pocketvcr.feature.player.ui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.ui.contents.ContentsEntry
import kotlin.time.Duration

@Immutable
internal data class PlayerList(
  val visible: Boolean,
  val entries: List<ContentsEntry>,
  val pictures: Map<PartId, ImageBitmap>,
  val running: Duration,
  val playing: PartId?,
  val at: () -> Duration,
)
