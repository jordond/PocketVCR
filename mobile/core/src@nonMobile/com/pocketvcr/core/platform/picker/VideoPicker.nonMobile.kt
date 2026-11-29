package com.pocketvcr.core.platform.picker

import androidx.compose.runtime.Composable
import com.pocketvcr.core.model.tape.video.VideoRef

@Composable
internal actual fun rememberVideoPicker(onPicked: (List<VideoRef>) -> Unit): VideoPicker =
  rememberFileVideoPicker(onPicked)
