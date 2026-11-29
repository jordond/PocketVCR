package com.pocketvcr.core.data.config

import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.config.ConfigContext
import com.pocketvcr.core.model.config.InstallId
import com.pocketvcr.core.platform.app.AppInfo
import com.pocketvcr.core.platform.app.AppLocale
import com.pocketvcr.core.platform.storage.BackupExclusion
import com.pocketvcr.core.platform.storage.PersistedFactory
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.serialization.Serializable
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

// The android app's backup rules name its file, `install_id.json`.
private const val InstallIdFile = "install_id"

@Serializable
private data class InstallIdRecord(
  val id: String? = null,
)

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultConfigContextSource(
  private val appInfo: AppInfo,
  private val membership: MembershipRepository,
  private val locale: AppLocale,
  persisted: PersistedFactory,
  private val backup: BackupExclusion,
) : ConfigContextSource {
  private val store = persisted.create(InstallIdFile, InstallIdRecord.serializer(), InstallIdRecord())

  override suspend fun current(): ConfigContext =
    ConfigContext(
      installId = installId(),
      platform = appInfo.platform,
      appVersion = appInfo.version,
      build = appInfo.build,
      locale = locale.languageTag,
      // Reads the stored standing, since at launch the in-memory one is a guest's until the read finishes.
      member = membership.storedStanding().isMember,
    )

  /**
   * Makes the app's own ID once and keeps it: never the store's ID for the customer. It is left out of
   * backups, so a restored or new phone makes its own.
   */
  @OptIn(ExperimentalUuidApi::class)
  private suspend fun installId(): InstallId {
    val stored = store.update { if (it.id != null) it else InstallIdRecord(Uuid.random().toString()) }
    // Runs every time, so a file made before the mark existed, or rewritten since, is marked too.
    backup.exclude(InstallIdFile)
    return InstallId(checkNotNull(stored.id))
  }
}
