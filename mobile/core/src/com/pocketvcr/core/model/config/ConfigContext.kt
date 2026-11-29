package com.pocketvcr.core.model.config

import com.pocketvcr.core.model.app.AppBuild
import com.pocketvcr.core.model.app.AppPlatform
import com.pocketvcr.core.model.app.AppVersion

/**
 * Carries only what the server needs to pick a document for this install, and nothing about the customer's videos.
 */
internal data class ConfigContext(
  // Random id the app makes once and keeps. Never the store's id for the customer.
  val installId: InstallId,
  val platform: AppPlatform,
  val appVersion: AppVersion?,
  // Null where the platform does not say.
  val build: AppBuild?,
  // A BCP 47 language tag.
  val locale: String,
  val member: Boolean,
)
