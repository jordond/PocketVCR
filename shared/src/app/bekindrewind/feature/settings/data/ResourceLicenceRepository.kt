package app.bekindrewind.feature.settings.data

import app.bekindrewind.core.di.AppScope
import app.bekindrewind.core.di.ResourceDispatcher
import app.bekindrewind.core.domain.licences.Licence
import app.bekindrewind.core.domain.licences.LicenceId
import app.bekindrewind.core.domain.licences.LicenceRepository
import app.bekindrewind.core.platform.app.AppInfo
import app.bekindrewind.core.platform.app.AppPlatform
import co.touchlab.kermit.Logger
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private const val IndexPath = "files/licences/libraries.json"
private const val TextsDirectory = "files/licences/texts/"

private val LicencesLog = Logger.withTag("Licences")

private val IndexJson = Json { ignoreUnknownKeys = true }

@Serializable
private class LibraryIndex(
  val libraries: List<LibraryEntry> = emptyList(),
)

@Serializable
private class LibraryEntry(
  val id: String,
  val name: String,
  val licenceName: String,
  val text: String,
  val version: String? = null,
  val platforms: List<String> = emptyList(),
)

private val PlatformsByName =
  mapOf(
    "android" to AppPlatform.Android,
    "ios" to AppPlatform.Ios,
    "desktop" to AppPlatform.Desktop,
    "web" to AppPlatform.Web,
  )

private fun LibraryEntry.shownOn(platform: AppPlatform): Boolean {
  val named = platforms.mapNotNull(PlatformsByName::get)
  return named.isEmpty() || platform in named
}

/** The licences the build bundled as resources: an index of libraries and one text file per licence. */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class ResourceLicenceRepository(
  private val files: LicenceFiles,
  private val appInfo: AppInfo,
  @ResourceDispatcher private val dispatcher: CoroutineDispatcher,
) : LicenceRepository {
  private val lock = Mutex()
  private var index: Map<LicenceId, LibraryEntry>? = null
  private val unreadTexts = mutableSetOf<LicenceId>()

  override suspend fun list(): List<Licence> =
    loaded()
      .filterValues { it.shownOn(appInfo.platform) }
      .map { (id, entry) -> Licence(id, entry.displayName(), entry.licenceName) }
      .sortedBy { it.name.lowercase() }

  override suspend fun text(id: LicenceId): String? {
    val entry = loaded()[id] ?: return null
    return try {
      withContext(dispatcher) { files.read(TextsDirectory + entry.text).decodeToString() }
    } catch (failure: CancellationException) {
      throw failure
    } catch (failure: Exception) {
      lock.withLock {
        if (unreadTexts.add(id)) LicencesLog.w(failure) { "Could not read the licence text ${entry.text}" }
      }
      null
    }
  }

  private suspend fun loaded(): Map<LicenceId, LibraryEntry> =
    lock.withLock { index ?: readIndex()?.also { index = it } ?: emptyMap() }

  private suspend fun readIndex(): Map<LicenceId, LibraryEntry>? =
    try {
      withContext(dispatcher) {
        val body = files.read(IndexPath).decodeToString()
        IndexJson.decodeFromString<LibraryIndex>(body).libraries.associateBy { LicenceId(it.id) }
      }
    } catch (failure: CancellationException) {
      throw failure
    } catch (failure: Exception) {
      LicencesLog.w(failure) { "Could not read the licence index" }
      null
    }

  private fun LibraryEntry.displayName(): String = if (version == null) name else "$name $version"
}
