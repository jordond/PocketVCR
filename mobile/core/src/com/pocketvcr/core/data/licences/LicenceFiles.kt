package com.pocketvcr.core.data.licences

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.resources.Res
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import org.jetbrains.compose.resources.ExperimentalResourceApi

internal interface LicenceFiles {
  /**
   * Reads a file in the bundled resources, and throws when there is none.
   */
  suspend fun read(path: String): ByteArray
}

@ContributesBinding(AppScope::class)
@Inject
internal class ResourceLicenceFiles : LicenceFiles {
  @OptIn(ExperimentalResourceApi::class)
  override suspend fun read(path: String): ByteArray = Res.readBytes(path)
}
