package com.pocketvcr.core.platform.sound

import com.pocketvcr.core.platform.app.AppContext
import space.kodio.core.AndroidAudioSystem

internal actual fun initAudioPlatform() = AndroidAudioSystem.setApplicationContext(AppContext.context)

internal actual val audioPlatformPlays: Boolean = true
