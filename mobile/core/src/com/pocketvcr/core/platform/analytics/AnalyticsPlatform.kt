package com.pocketvcr.core.platform.analytics

import com.pocketvcr.core.model.app.ServerAddress
import okio.FileSystem
import okio.Path

/**
 * The queue lives in the cache, which is not backed up and the system may empty, which only loses counts.
 */
internal class AnalyticsPlatform(
  val files: FileSystem,
  val cacheDirectory: Path,
  val sender: EventSender,
  val facts: DeviceFacts,
)

/**
 * Null on desktop and web, which count nothing.
 */
internal expect fun platformAnalytics(serverAddress: suspend () -> ServerAddress?): AnalyticsPlatform?
