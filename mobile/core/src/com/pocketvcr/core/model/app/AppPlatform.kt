package com.pocketvcr.core.model.app

internal enum class AppPlatform {
  Android,
  Ios,
  Desktop,
  Web,
  ;

  /**
   * Gives the name the config server's request, the head of a batch of usage counts and the bundled licence index use.
   */
  val wire: String get() = name.lowercase()
}
