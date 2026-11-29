package com.pocketvcr.ui.copy

import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.picture_shape_4_3
import com.pocketvcr.resources.picture_shape_original
import com.pocketvcr.resources.picture_shape_square
import com.pocketvcr.resources.picture_shape_vertical
import com.pocketvcr.resources.picture_shape_widescreen
import org.jetbrains.compose.resources.StringResource

internal val PictureShape.label: StringResource
  get() =
    when (this) {
      PictureShape.Original -> Res.string.picture_shape_original
      PictureShape.FourByThree -> Res.string.picture_shape_4_3
      PictureShape.Widescreen -> Res.string.picture_shape_widescreen
      PictureShape.Square -> Res.string.picture_shape_square
      PictureShape.Vertical -> Res.string.picture_shape_vertical
    }
