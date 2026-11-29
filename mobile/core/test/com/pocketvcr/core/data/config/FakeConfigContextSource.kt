package com.pocketvcr.core.data.config

import com.pocketvcr.core.model.app.AppPlatform
import com.pocketvcr.core.model.config.ConfigContext
import com.pocketvcr.core.model.config.InstallId

internal class FakeConfigContextSource(
  var context: ConfigContext =
    ConfigContext(
      installId = InstallId("install-1"),
      platform = AppPlatform.Android,
      appVersion = null,
      build = null,
      locale = "en-CA",
      member = false,
    ),
) : ConfigContextSource {
  var failure: Exception? = null

  var reads = 0
    private set

  override suspend fun current(): ConfigContext {
    reads++
    return failure?.let { throw it } ?: context
  }
}
