package com.pocketvcr.core.platform.store

/** `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml` in `mobile/android` name the files. */
internal actual fun platformStoreBackup(): StoreBackup = NoStoreBackup
