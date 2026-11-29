package com.pocketvcr.core.data.config

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

/**
 * Keeps the `ETag` a document was served under as the server wrote it, quotes and all.
 */
@Serializable
@JvmInline
internal value class ConfigTag(
  val value: String,
)
