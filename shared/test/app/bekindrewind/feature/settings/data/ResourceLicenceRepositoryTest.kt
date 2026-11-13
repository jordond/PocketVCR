package app.bekindrewind.feature.settings.data

import app.bekindrewind.core.domain.licences.LicenceId
import app.bekindrewind.core.platform.app.AppPlatform
import app.bekindrewind.core.platform.app.FakeAppInfo
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

private const val IndexPath = "files/licences/libraries.json"

class ResourceLicenceRepositoryTest {
  private fun TestScope.repository(
    files: FakeLicenceFiles,
    platform: AppPlatform = AppPlatform.Android,
  ) = ResourceLicenceRepository(files, FakeAppInfo(platform = platform), UnconfinedTestDispatcher(testScheduler))

  private fun entry(
    id: String,
    platforms: String = "",
  ) = """{ "id": "$id", "name": "$id", "licenceName": "MIT License", "text": "mit.txt"$platforms }"""

  private fun index(vararg libraries: String) = """{ "libraries": [ ${libraries.joinToString()} ] }"""

  @Test
  fun list_indexWithEntries_isSortedByName() =
    runTest {
      val files =
        FakeLicenceFiles(
          mapOf(
            IndexPath to
              index(
                """{ "id": "z", "name": "Zebra", "licence": "MIT", "licenceName": "MIT License", "text": "mit.txt" }""",
                """{ "id": "a", "name": "apple", "licence": "MIT", "licenceName": "MIT License", "text": "mit.txt" }""",
                """{ "id": "m", "name": "Mango", "licence": "MIT", "licenceName": "MIT License", "text": "mit.txt" }""",
              ),
          ),
        )

      val names = repository(files).list().map { it.name }

      assertEquals(listOf("apple", "Mango", "Zebra"), names)
    }

  @Test
  fun list_entryWithVersion_showsItInTheName() =
    runTest {
      val files =
        FakeLicenceFiles(
          mapOf(
            IndexPath to
              index(
                """{ "id": "kodio", "name": "Kodio", "version": "0.1.5-jordond.2", "licence": "Apache-2.0",
                  "licenceName": "Apache License 2.0", "text": "apache-2.0.txt", "url": null }""",
              ),
          ),
        )

      val licence = repository(files).list().single()

      assertEquals("Kodio 0.1.5-jordond.2", licence.name)
      assertEquals("Apache License 2.0", licence.licenceName)
    }

  @Test
  fun list_indexMissing_isEmpty() =
    runTest {
      assertEquals(emptyList(), repository(FakeLicenceFiles()).list())
    }

  @Test
  fun list_indexRead_isReadOnce() =
    runTest {
      val files = FakeLicenceFiles(mapOf(IndexPath to index(entry("a"))))
      val repository = repository(files)

      repository.list()
      repository.list()

      assertEquals(listOf(IndexPath), files.reads)
    }

  @Test
  fun list_unknownFields_areIgnored() =
    runTest {
      val files =
        FakeLicenceFiles(
          mapOf(
            IndexPath to
              """{ "generated": 1, "libraries": [ { "id": "a", "name": "Apple", "licenceName": "MIT License",
                "text": "mit.txt", "extra": { "x": [1] } } ] }""",
          ),
        )

      assertEquals(listOf("Apple"), repository(files).list().map { it.name })
    }

  @Test
  fun list_indexFailsThenReads_recovers() =
    runTest {
      val files = FakeLicenceFiles()
      val repository = repository(files)

      assertEquals(emptyList(), repository.list())
      files.add(IndexPath, index(entry("a")))

      assertEquals(listOf("a"), repository.list().map { it.name })
    }

  @Test
  fun list_libraryForAnotherPlatform_isHidden() =
    runTest {
      val libraries = index(entry("a", """, "platforms": ["ios"]"""), entry("b", """, "platforms": ["android"]"""))
      val files = FakeLicenceFiles(mapOf(IndexPath to libraries))

      assertEquals(listOf("b"), repository(files, AppPlatform.Android).list().map { it.name })
    }

  @Test
  fun list_libraryWithoutPlatforms_isShownEverywhere() =
    runTest {
      val files = FakeLicenceFiles(mapOf(IndexPath to index(entry("a"), entry("b", """, "platforms": []"""))))

      AppPlatform.entries.forEach { platform ->
        assertEquals(listOf("a", "b"), repository(files, platform).list().map { it.name })
      }
    }

  @Test
  fun list_unknownPlatformString_isIgnored() =
    runTest {
      val files = FakeLicenceFiles(mapOf(IndexPath to index(entry("a", """, "platforms": ["playstation", "ios"]"""))))

      assertEquals(listOf("a"), repository(files, AppPlatform.Ios).list().map { it.name })
      assertEquals(emptyList(), repository(files, AppPlatform.Web).list().map { it.name })
    }

  @Test
  fun text_knownId_readsItsFile() =
    runTest {
      val files =
        FakeLicenceFiles(
          mapOf(
            IndexPath to index("""{ "id": "a", "name": "Apple", "licenceName": "MIT License", "text": "mit.txt" }"""),
            "files/licences/texts/mit.txt" to "Permission is hereby granted",
          ),
        )

      assertEquals("Permission is hereby granted", repository(files).text(LicenceId("a")))
    }

  @Test
  fun text_fileMissing_isNull() =
    runTest {
      val files =
        FakeLicenceFiles(
          mapOf(
            IndexPath to index("""{ "id": "a", "name": "Apple", "licenceName": "MIT License", "text": "mit.txt" }"""),
          ),
        )

      assertNull(repository(files).text(LicenceId("a")))
    }
}
