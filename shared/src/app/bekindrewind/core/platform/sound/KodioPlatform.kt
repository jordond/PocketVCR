package app.bekindrewind.core.platform.sound

/** Gives the audio library what it needs on this platform. Safe to call more than once. */
internal expect fun initAudioPlatform()

/** False on platforms where sound has not been tried, so they stay silent. */
internal expect val audioPlatformPlays: Boolean
