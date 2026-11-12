package app.bekindrewind.core.platform.sound

import io.github.vinceglb.filekit.FileKit
import io.github.vinceglb.filekit.context
import space.kodio.core.AndroidAudioSystem

internal actual fun initAudioPlatform() = AndroidAudioSystem.setApplicationContext(FileKit.context)

internal actual val audioPlatformPlays: Boolean = true
