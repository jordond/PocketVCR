package com.pocketvcr.core.platform.storage

import com.pocketvcr.core.di.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

/**
 * Keeps a store out of backups, for a value that must not come back on another phone or after a restore.
 * Android leaves it out through the manifest's backup rules, so only iOS marks the file.
 */
internal interface BackupExclusion {
  /**
   * Call after the store is written: a file not yet made is not marked.
   */
  fun exclude(name: String)
}

internal object NoBackupExclusion : BackupExclusion {
  override fun exclude(name: String) = Unit
}

internal expect fun platformBackupExclusion(): BackupExclusion

@BindingContainer
@ContributesTo(AppScope::class)
internal object BackupExclusionBindings {
  @Provides
  fun provideBackupExclusion(): BackupExclusion = platformBackupExclusion()
}
