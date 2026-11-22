package com.pocketvcr.feature.config.data

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.ConfigContext
import com.pocketvcr.core.domain.config.ConfigContextSource
import com.pocketvcr.core.domain.config.InstallId
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.platform.app.AppInfo
import com.pocketvcr.core.platform.app.AppLocale
import com.pocketvcr.core.platform.store.StoreBackup
import com.pocketvcr.core.platform.store.StoreFactory
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.serialization.Serializable
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Its file, `install_id.json`, is named in the android app's backup rules. */
internal const val InstallIdStore = "install_id"

@Serializable
internal data class StoredInstallId(
  val id: String? = null,
)

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultConfigContextSource(
  private val appInfo: AppInfo,
  private val membership: MembershipRepository,
  private val locale: AppLocale,
  stores: StoreFactory,
  private val backup: StoreBackup,
) : ConfigContextSource {
  private val store = stores.create(InstallIdStore, StoredInstallId.serializer(), StoredInstallId())

  override suspend fun current(): ConfigContext =
    ConfigContext(
      installId = installId(),
      platform = appInfo.platform,
      appVersion = appInfo.version,
      build = appInfo.build,
      locale = locale.languageTag,
      // The stored standing, since at launch the one in hand is a guest's until it has been read.
      member = membership.storedStanding().isMember,
    )

  /**
   * The app's own, made once and kept: never the store's id for the customer. It is left out
   * of backups, so a restored or new phone makes its own.
   */
  @OptIn(ExperimentalUuidApi::class)
  private suspend fun installId(): InstallId {
    val stored = store.update { if (it.id != null) it else StoredInstallId(Uuid.random().toString()) }
    // Each time, so a file made before the mark existed, or written again, is marked too.
    backup.exclude(InstallIdStore)
    return InstallId(checkNotNull(stored.id))
  }
}
