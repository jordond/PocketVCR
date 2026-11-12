package app.bekindrewind.core.platform.files

import androidx.compose.runtime.Composable
import app.bekindrewind.core.domain.tape.VideoRef

@Composable
actual fun rememberVideoPicker(onPicked: (VideoRef) -> Unit): VideoPicker = rememberFileVideoPicker(onPicked)
