package com.pocketvcr.core.platform.files

import androidx.compose.runtime.Composable
import com.pocketvcr.core.domain.tape.VideoRef

@Composable
actual fun rememberVideoPicker(onPicked: (List<VideoRef>) -> Unit): VideoPicker = rememberFileVideoPicker(onPicked)
