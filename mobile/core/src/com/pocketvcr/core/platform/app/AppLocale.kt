package com.pocketvcr.core.platform.app

import androidx.compose.ui.text.intl.Locale
import com.pocketvcr.core.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

/** The language the device is set to, for what the app tells a server about itself. */
interface AppLocale {
  /** A BCP 47 language tag, such as `en-CA`. */
  val languageTag: String
}

@ContributesBinding(AppScope::class)
@Inject
internal class ComposeAppLocale : AppLocale {
  override val languageTag: String get() = Locale.current.toLanguageTag()
}
