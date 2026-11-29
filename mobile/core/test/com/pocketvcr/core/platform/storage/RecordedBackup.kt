package com.pocketvcr.core.platform.storage

internal class RecordedBackup : BackupExclusion {
  val excluded = mutableListOf<String>()

  override fun exclude(name: String) {
    excluded += name
  }
}
