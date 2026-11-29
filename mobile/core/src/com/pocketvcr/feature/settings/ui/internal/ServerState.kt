package com.pocketvcr.feature.settings.ui.internal

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.app.ServerAddress
import com.pocketvcr.core.model.config.ConfigSync
import com.pocketvcr.core.model.config.InstallId
import com.pocketvcr.core.model.config.SyncOutcome
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

private val PrettyJson = Json { prettyPrint = true }

@Immutable
internal data class ServerState(
  /**
   * Null for the built-in address.
   */
  val chosen: ServerAddress? = null,
  /**
   * Null when the build was given no server.
   */
  val builtIn: ServerAddress? = null,
  /**
   * Local time, such as `2026-11-21 09:05`, null while there was none.
   */
  val syncedAt: String? = null,
  val last: SyncOutcome? = null,
  val document: String? = null,
  val installId: InstallIdRead = InstallIdRead.Unread,
) {
  companion object {
    fun of(
      sync: ConfigSync,
      chosen: ServerAddress?,
      builtIn: ServerAddress?,
      zone: TimeZone,
      installId: InstallIdRead = InstallIdRead.Unread,
    ): ServerState =
      ServerState(
        chosen = chosen,
        builtIn = builtIn,
        syncedAt =
          sync.lastSyncedAt?.toLocalDateTime(zone)?.let {
            "${it.date} ${it.hour.toString().padStart(2, '0')}:${it.minute.toString().padStart(2, '0')}"
          },
        last = sync.last,
        document = sync.raw?.let(::prettyDocument),
        installId = installId,
      )
  }
}

@Immutable
internal sealed interface InstallIdRead {
  data object Unread : InstallIdRead

  /**
   * The screen opened again tries again.
   */
  data object Failed : InstallIdRead

  data class Read(
    val id: InstallId,
  ) : InstallIdRead
}

/**
 * As it came when it is not JSON.
 */
internal fun prettyDocument(raw: String): String =
  try {
    PrettyJson.encodeToString(JsonElement.serializer(), PrettyJson.parseToJsonElement(raw))
  } catch (_: IllegalArgumentException) {
    raw
  }
