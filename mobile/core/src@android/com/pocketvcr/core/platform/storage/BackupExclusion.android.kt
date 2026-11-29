package com.pocketvcr.core.platform.storage

/**
 * `backup_rules.xml` and `data_extraction_rules.xml` in `mobile/android` name the files.
 */
internal actual fun platformBackupExclusion(): BackupExclusion = NoBackupExclusion
