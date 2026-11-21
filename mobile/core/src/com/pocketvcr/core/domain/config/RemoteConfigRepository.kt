package com.pocketvcr.core.domain.config

import com.pocketvcr.core.domain.app.AppPlatform
import com.pocketvcr.core.domain.app.AppVersion
import kotlinx.coroutines.flow.StateFlow
import kotlin.jvm.JvmInline

/**
 * The display config this install uses. It starts on the last document stored, else the
 * default, so no screen waits on the network for it.
 */
interface RemoteConfigRepository {
  /**
   * Null until the stored document has been read, so that a placement it switches off is not
   * drawn for a frame at launch. Then the stored document, else the default.
   */
  val config: StateFlow<RemoteConfig?>

  /** Asks the source for a newer document, and keeps it when one comes. A failure is logged, never thrown. */
  suspend fun refresh()
}

/** A development build's way to preview a document without a backend. It wins over stored and fetched ones. */
interface RemoteConfigOverride {
  val available: Boolean

  /** The document to use in place of the repository's, or null to use the repository's. */
  val config: StateFlow<RemoteConfig?>

  fun set(config: RemoteConfig?)
}

/** Where a document comes from. The server's API fills this one seam later. */
interface RemoteConfigSource {
  /** The document meant for [context], or null when there is none to give. */
  suspend fun fetch(context: ConfigContext): RemoteConfig?
}

/** This install, the id the server targets and buckets it by. */
@JvmInline
value class InstallId(
  val value: String,
)

/** What the server needs to pick a document for this install. Nothing about the customer's videos. */
data class ConfigContext(
  /** The app's own random id, made once and kept, and never the store's id for the customer. */
  val installId: InstallId,
  val platform: AppPlatform,
  val appVersion: AppVersion?,
  /** Null where the platform does not say. */
  val build: String?,
  /** A BCP 47 language tag. */
  val locale: String,
  val member: Boolean,
)

/** Makes the [ConfigContext] for a fetch. */
interface ConfigContextSource {
  suspend fun current(): ConfigContext
}
