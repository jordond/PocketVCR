package app.bekindrewind.feature.settings.data

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.resources.Res
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import org.jetbrains.compose.resources.ExperimentalResourceApi

internal interface LicenceFiles {
  /** The bytes of a file in the bundled resources, which throws when there is none. */
  suspend fun read(path: String): ByteArray
}

@ContributesBinding(AppScope::class)
@Inject
internal class ResourceLicenceFiles : LicenceFiles {
  @OptIn(ExperimentalResourceApi::class)
  override suspend fun read(path: String): ByteArray = Res.readBytes(path)
}
