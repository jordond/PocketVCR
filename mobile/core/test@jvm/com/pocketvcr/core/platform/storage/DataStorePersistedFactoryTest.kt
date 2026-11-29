package com.pocketvcr.core.platform.storage

import com.pocketvcr.core.model.look.TapeSpeed
import com.pocketvcr.core.model.settings.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okio.FileSystem
import okio.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

private const val FileName = "settings"

@OptIn(ExperimentalUuidApi::class)
class DataStorePersistedFactoryTest {
  private val fileSystem = FileSystem.SYSTEM
  private val directory: Path = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "store-test-${Uuid.random()}"
  private val file: Path = directory / "$FileName.json"
  private val changed = AppSettings(autoPlay = false, tapeSpeed = TapeSpeed.LP)

  @AfterTest
  fun deleteDirectory() = fileSystem.deleteRecursively(directory)

  @Test
  fun data_withNothingStored_isTheDefault() =
    runTest {
      assertEquals(AppSettings(), launch().data.first())
    }

  @Test
  fun update_writesTheValueAsJson() =
    runTest {
      launch().update { changed }

      val stored = fileSystem.read(file) { readUtf8() }
      assertEquals(changed, Json.decodeFromString(AppSettings.serializer(), stored))
    }

  @Test
  fun data_afterARelaunch_isWhatWasStored() =
    runTest {
      val firstLaunch = CoroutineScope(coroutineContext + Job())
      launch(firstLaunch).update { changed }
      firstLaunch.coroutineContext.job.cancelAndJoin()

      assertEquals(changed, launch().data.first())
    }

  @Test
  fun data_whenTheFileIsNotJson_isTheDefault() =
    runTest {
      write("not json")

      assertEquals(AppSettings(), launch().data.first())
    }

  @Test
  fun data_whenTheFileHasAnotherShape_isTheDefault() =
    runTest {
      write("""{"autoPlay":"sometimes","removedSetting":3}""")

      assertEquals(AppSettings(), launch().data.first())
    }

  @Test
  fun data_whenTheFileHasARemovedField_keepsTheRest() =
    runTest {
      write("""{"autoPlay":false,"removedSetting":3}""")

      assertEquals(AppSettings(autoPlay = false), launch().data.first())
    }

  @Test
  fun update_afterAnUnreadableFile_storesTheChangeToTheDefault() =
    runTest {
      write("not json")
      val firstLaunch = CoroutineScope(coroutineContext + Job())
      launch(firstLaunch).update { it.copy(autoPlay = false) }
      firstLaunch.coroutineContext.job.cancelAndJoin()

      assertEquals(AppSettings(autoPlay = false), launch().data.first())
    }

  private fun TestScope.launch(scope: CoroutineScope = backgroundScope): Persisted<AppSettings> =
    DataStorePersistedFactory(FilePersistedStorage(fileSystem) { directory }, scope)
      .create(FileName, AppSettings.serializer(), AppSettings())

  private fun write(text: String) {
    fileSystem.createDirectories(directory)
    fileSystem.write(file) { writeUtf8(text) }
  }
}
