package com.pocketvcr.core.platform.storage

/**
 * Leaves the marking to `backup_rules.xml` and `data_extraction_rules.xml` in `mobile/android`, which
 * exclude the stores named there and the whole [CopiesDirectory] under filesDir.
 */
internal actual fun platformBackupExclusion(): BackupExclusion = NoBackupExclusion
