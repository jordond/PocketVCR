package com.pocketvcr.core.platform.storage

import okio.FileSystem
import okio.ForwardingFileSystem
import okio.Path
import java.util.concurrent.atomic.AtomicInteger

private const val BeforeMakingMillis = 50L

/**
 * Waits before making a directory, so callers that start together all look before any makes it, as on a busy phone.
 */
internal class OverlappingFileSystem : ForwardingFileSystem(FileSystem.SYSTEM) {
  private val late = AtomicInteger()
  private val made = AtomicInteger()

  val madeTooLate: Int get() = late.get()

  val makes: Int get() = made.get()

  val directories: StorageDirectories = SystemDirectories(this)

  override fun createDirectory(
    dir: Path,
    mustCreate: Boolean,
  ) {
    made.incrementAndGet()
    Thread.sleep(BeforeMakingMillis)
    if (exists(dir)) late.incrementAndGet()
    super.createDirectory(dir, mustCreate)
  }
}
