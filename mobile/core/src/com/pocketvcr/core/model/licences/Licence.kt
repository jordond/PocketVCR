package com.pocketvcr.core.model.licences

import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline

@JvmInline
internal value class LicenceId(
  val value: String,
)

@Immutable
internal data class Licence(
  val id: LicenceId,
  val name: String,
  val licenceName: String,
)
