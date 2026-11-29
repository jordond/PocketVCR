package com.pocketvcr.core.model.tape

import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline

@JvmInline
@Serializable
internal value class TapeId(
  val value: String,
)
