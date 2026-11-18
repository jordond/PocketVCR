package com.pocketvcr.core.platform.files

import okio.FileSystem
import okio.ForwardingFileSystem
import okio.Path
import java.util.concurrent.atomic.AtomicInteger

private const val BeforeMakingMillis = 50L

/**
 * The real file system, waiting before it makes a directory so that callers that start together
 * have all looked for the directory before any of them makes it, as they do on a busy phone.
 */
internal class OverlappingFileSystem : ForwardingFileSystem(FileSystem.SYSTEM) {
  private val late = AtomicInteger()
  private val made = AtomicInteger()

  /** How many times a directory was there already when it came to be made. */
  val madeTooLate: Int get() = late.get()

  val makes: Int get() = made.get()

  val directories: Directories = SystemDirectories(this)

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
