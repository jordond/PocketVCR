package com.pocketvcr.core.platform.storage

/**
 * Leaves the marking to `backup_rules.xml` and `data_extraction_rules.xml` in `mobile/android`, which
 * exclude the stores named there, and [CopiesDirectory] from cloud backup.
 */
internal actual fun platformBackupExclusion(): BackupExclusion = NoBackupExclusion
