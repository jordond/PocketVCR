package com.pocketvcr.core.model.config

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

@Serializable
@JvmInline
internal value class ExperimentKey(
  val value: String,
) {
  val attribute: String get() = "exp_$value"
}
