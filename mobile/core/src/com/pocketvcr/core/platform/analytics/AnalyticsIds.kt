package com.pocketvcr.core.platform.analytics

import com.pocketvcr.core.platform.store.StoreBackup
import com.pocketvcr.core.platform.store.StoreFactory
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Its file, `usage_counts.json`, is named in the android app's backup rules. */
internal const val AnalyticsStore = "usage_counts"

@Serializable
internal data class StoredAnalytics(
  /** The analytics ID, or null while none has been made or the switch is off. */
  val id: String? = null,
  /** An ID the server has been asked to erase and has not said it did. Asked once more at the next launch. */
  val erase: String? = null,
  /** The day the app was first opened, in days since 1970, for "days since first open". It is no identifier and outlives the switch. */
  val firstOpenDay: Long? = null,
  /** Whether a tape has ever been played, for the first play. */
  val played: Boolean = false,
)

/**
 * The analytics ID: random, made for the usage counts alone, never the config's install ID
 * or the Support ID, and never joined to either. It is made when the first batch is
 * written, deleted when the switch goes off, and left out of backups, so a restored or new phone
 * makes its own. The store is opened on its first use, not at launch.
 */
internal class AnalyticsIds(
  stores: StoreFactory,
  private val backup: StoreBackup,
) {
  private val store by lazy { stores.create(AnalyticsStore, StoredAnalytics.serializer(), StoredAnalytics()) }

  /** The ID when it has been read or made since launch, without touching the disk. */
  var known: String? = null
    private set

  @OptIn(ExperimentalUuidApi::class)
  fun newId(): String = Uuid.random().toString()

  /** The ID, made now when there is none. */
  suspend fun id(): String {
    known?.let { return it }
    val stored = update { if (it.id != null) it else it.copy(id = newId()) }
    return checkNotNull(stored.id).also { known = it }
  }

  /** Deletes the ID and remembers it as one to erase. The ID that was, or null when there was none. */
  suspend fun forget(): String? {
    val before = store.data.first().id
    known = null
    // No ID was ever made: nothing to erase, and nothing to write.
    if (before == null) return null
    update { it.copy(id = null, erase = before) }
    return before
  }

  /** The server said it erased [id], or has been asked the one more time it gets. */
  suspend fun erased(id: String) {
    update { if (it.erase == id) it.copy(erase = null) else it }
  }

  suspend fun pendingErasure(): String? = store.data.first().erase

  /** The day the app was first opened, which is [today] when this is the first time. */
  suspend fun firstOpenDay(today: Long): Long =
    checkNotNull(update { if (it.firstOpenDay != null) it else it.copy(firstOpenDay = today) }.firstOpenDay)

  /** True the first time it is asked, and never again. */
  suspend fun firstPlay(): Boolean {
    if (store.data.first().played) return false
    update { it.copy(played = true) }
    return true
  }

  private suspend fun update(block: (StoredAnalytics) -> StoredAnalytics): StoredAnalytics {
    val stored = store.update(block)
    // Each time: a store is rewritten by replacing its file, which drops the mark.
    backup.exclude(AnalyticsStore)
    return stored
  }
}
