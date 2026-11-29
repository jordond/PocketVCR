package com.pocketvcr.core.model.config

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

@Serializable
@JvmInline
internal value class ExperimentVariant(
  val value: String,
)
