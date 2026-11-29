package com.pocketvcr.core.data.analytics

import com.pocketvcr.core.platform.storage.BackupExclusion
import com.pocketvcr.core.platform.storage.PersistedFactory
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

// The android app's backup rules name its file, `usage_counts.json`.
internal const val AnalyticsFile = "usage_counts"

/**
 * Keeps [id] null while none has been made or the switch is off. [toErase] holds every ID the server
 * was asked to erase and has not said it did, asked for again at each launch until it does.
 * [firstOpenDay] is in days since 1970, for "days since first open": it is no identifier and outlives
 * the switch. Nothing reads [played], and it stays so a stored record keeps its shape.
 */
@Serializable
private data class AnalyticsIdsRecord(
  val id: String? = null,
  val toErase: Set<String> = emptySet(),
  val firstOpenDay: Long? = null,
  val played: Boolean = false,
)

/**
 * Keeps the analytics ID: random, made for the usage counts alone, never the config's install ID or
 * the Support ID, and never joined to either. It is made when the first batch is written, deleted
 * when the switch goes off, and left out of backups, so a restored or new phone makes its own. The
 * store is opened on its first use, not at launch.
 */
internal class AnalyticsIds(
  persisted: PersistedFactory,
  private val backup: BackupExclusion,
) {
  private val store by lazy { persisted.create(AnalyticsFile, AnalyticsIdsRecord.serializer(), AnalyticsIdsRecord()) }

  /**
   * Gives the ID when it was read or made since launch, without touching the disk.
   */
  var known: String? = null
    private set

  @OptIn(ExperimentalUuidApi::class)
  fun newId(): String = Uuid.random().toString()

  suspend fun id(): String {
    known?.let { return it }
    val stored = update { if (it.id != null) it else it.copy(id = newId()) }
    return checkNotNull(stored.id).also { known = it }
  }

  /**
   * Deletes the ID and remembers it as one to erase. Gives the ID that was, or null when there was none.
   */
  suspend fun forget(): String? {
    val before = store.data.first().id
    known = null
    if (before == null) return null
    update { it.copy(id = null, toErase = it.toErase + before) }
    return before
  }

  /**
   * Stops asking to erase [id], once the server said it erased it.
   */
  suspend fun erased(id: String) {
    update { if (id in it.toErase) it.copy(toErase = it.toErase - id) else it }
  }

  suspend fun pendingErasures(): Set<String> = store.data.first().toErase

  suspend fun firstOpenDay(today: Long): Long =
    checkNotNull(update { if (it.firstOpenDay != null) it else it.copy(firstOpenDay = today) }.firstOpenDay)

  private suspend fun update(block: (AnalyticsIdsRecord) -> AnalyticsIdsRecord): AnalyticsIdsRecord {
    val stored = store.update(block)
    // Runs every time, because a store is rewritten by replacing its file, which drops the mark.
    backup.exclude(AnalyticsFile)
    return stored
  }
}
