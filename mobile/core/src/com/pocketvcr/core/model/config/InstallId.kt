package com.pocketvcr.core.model.config

import kotlin.jvm.JvmInline

/**
 * Identifies this install, which the server targets and buckets by.
 */
@JvmInline
internal value class InstallId(
  val value: String,
)
