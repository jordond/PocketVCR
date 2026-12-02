package com.pocketvcr.feature.library.ui.contents

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.pocketvcr.core.model.tape.PartId

/**
 * Holds the picture of [part] at the place on the tape last looked at.
 */
@Immutable
internal data class TapeStill(
  val part: PartId,
  val picture: ImageBitmap,
)
