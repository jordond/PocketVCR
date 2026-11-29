package com.pocketvcr.core.model.trim

import kotlin.time.Duration

internal data class PartNumbering(
  val number: Int,
  val of: Int,
  val mark: Duration,
)
