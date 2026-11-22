package com.pocketvcr.core.platform.store

import com.pocketvcr.core.di.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

/**
 * Keeps a store out of the device's backups, for a value that must not come back on another phone
 * or after a restore. Android leaves the file out through the backup rules in the app's manifest,
 * so only iOS marks the file; desktop and web have no backup to leave it out of.
 */
interface StoreBackup {
  /** Leaves the store called [name] out of backups. Call it after the store is written: a file not yet made is not marked. */
  fun exclude(name: String)
}

internal object NoStoreBackup : StoreBackup {
  override fun exclude(name: String) = Unit
}

internal expect fun platformStoreBackup(): StoreBackup

@BindingContainer
@ContributesTo(AppScope::class)
internal object StoreBackupBindings {
  @Provides
  fun provideStoreBackup(): StoreBackup = platformStoreBackup()
}
