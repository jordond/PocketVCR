package com.pocketvcr.core.data.config

import com.pocketvcr.core.model.config.ConfigContext

internal interface ConfigContextSource {
  suspend fun current(): ConfigContext
}
