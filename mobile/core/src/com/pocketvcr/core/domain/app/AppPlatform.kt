package com.pocketvcr.core.domain.app

import kotlin.jvm.JvmInline

/** The app's version as its platform names it. */
@JvmInline
value class AppVersion(
  val value: String,
)

enum class AppPlatform { Android, Ios, Desktop, Web }
