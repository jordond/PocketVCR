package com.pocketvcr.feature.settings.ui.internal

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.domain.config.ConfigSync
import com.pocketvcr.core.domain.config.InstallId
import com.pocketvcr.core.domain.config.ServerAddress
import com.pocketvcr.core.domain.config.SyncOutcome
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

private val PrettyJson = Json { prettyPrint = true }

/** What the internal settings show of the display config's server (screens.md section 10j). */
@Immutable
internal data class ServerState(
  /** The address a development build chose, null for production. */
  val chosen: ServerAddress? = null,
  /** The local time of the last answer, such as `2026-11-21 09:05`, null while there was none. */
  val syncedAt: String? = null,
  val last: SyncOutcome? = null,
  /** The last document as the server sent it, indented, null while nothing has been fetched. */
  val document: String? = null,
  /** This install's id, the one the id allowlist lists. */
  val installId: InstallIdRead = InstallIdRead.Unread,
) {
  companion object {
    fun of(
      sync: ConfigSync,
      chosen: ServerAddress?,
      zone: TimeZone,
      installId: InstallIdRead = InstallIdRead.Unread,
    ): ServerState =
      ServerState(
        chosen = chosen,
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

/** Where the read of the install id stands. */
@Immutable
internal sealed interface InstallIdRead {
  data object Unread : InstallIdRead

  /** Its store could not be read; the screen opened again tries again. */
  data object Failed : InstallIdRead

  data class Read(
    val id: InstallId,
  ) : InstallIdRead
}

/** [raw] indented, or as it came when it is not JSON. */
internal fun prettyDocument(raw: String): String =
  try {
    PrettyJson.encodeToString(JsonElement.serializer(), PrettyJson.parseToJsonElement(raw))
  } catch (_: IllegalArgumentException) {
    raw
  }
