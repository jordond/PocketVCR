package licences

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LicencesTest {
  @Test
  fun appLicenceText_isTheRepositoryLicence() {
    var directory: java.io.File? = java.io.File(System.getProperty("user.dir")).absoluteFile
    while (directory != null && !directory.resolve("tools/licences/texts").isDirectory) directory = directory.parentFile
    val root = assertNotNull(directory, "no repository root above ${System.getProperty("user.dir")}")

    assertEquals(
      root.resolve("LICENSE").readText(),
      root.resolve("tools/licences/texts/pocketvcr-gpl-3.0-or-later.txt").readText(),
      "tools/licences/texts/pocketvcr-gpl-3.0-or-later.txt must be a copy of LICENSE",
    )
  }

  @Test
  fun spdx_apacheAndMitNames_areNormalised() {
    assertEquals("Apache-2.0", SpdxLicences.fromPom("The Apache Software License, Version 2.0", null)?.id)
    assertEquals("Apache-2.0", SpdxLicences.fromPom(null, "https://www.apache.org/licenses/LICENSE-2.0.txt")?.id)
    assertEquals("MIT", SpdxLicences.fromPom("The MIT License", "http://opensource.org/licenses/MIT")?.id)
    assertNull(SpdxLicences.fromPom("Eclipse Public License", null))
  }

  @Test
  fun choose_apacheOrLgpl_takesApache() {
    val lgpl = SpdxLicences.fromPom("LGPL-2.1-or-later", null)
    val apache = SpdxLicences.fromPom("Apache-2.0", null)

    assertEquals("Apache-2.0", SpdxLicences.choose(listOfNotNull(lgpl, apache))?.id)
  }

  @Test
  fun choose_twoWeakCopyleftLicences_takesTheFirstInTheList() {
    val mpl = SpdxLicences.byId("MPL-2.0")
    val lgpl = SpdxLicences.byId("LGPL-2.1-only")

    assertEquals("MPL-2.0", SpdxLicences.choose(listOfNotNull(lgpl, mpl))?.id)
  }

  @Test
  fun spdx_lgplThree_isNotMappedToTwoPointOne() {
    assertNull(
      SpdxLicences.fromPom("GNU Lesser General Public License v3.0", "https://www.gnu.org/licenses/lgpl-3.0.html"),
    )
    assertNull(SpdxLicences.fromPom("LGPL-3.0-or-later", null))
  }

  @Test
  fun spdx_lgplWithoutVersion_isAProblem() {
    assertNull(SpdxLicences.fromPom("GNU Lesser General Public License", "http://www.gnu.org/copyleft/lesser.html"))
    assertNull(SpdxLicences.fromPom("LGPL", null))
  }

  @Test
  fun spdx_lgplVersions_areMatchedExactly() {
    assertEquals("LGPL-2.1-only", SpdxLicences.fromPom("GNU Lesser General Public License, version 2.1", null)?.id)
    assertEquals("LGPL-2.1-or-later", SpdxLicences.fromPom("LGPL-2.1-or-later", null)?.id)
    assertEquals("LGPL-2.1-or-later", SpdxLicences.fromPom("LGPL 2.1+", null)?.id)
    assertEquals("LGPL-2.0-or-later", SpdxLicences.fromPom("GNU Library General Public License v2 or later", null)?.id)
  }

  @Test
  fun spdx_androidSdkTerms_areKnown() {
    assertEquals(
      "LicenseRef-Android-SDK",
      SpdxLicences
        .fromPom("Android Software Development Kit License", "https://developer.android.com/studio/terms.html")
        ?.id,
    )
  }

  @Test
  fun spdx_playCoreTerms_areKnown() {
    assertEquals(
      "LicenseRef-Play-Core-SDK",
      SpdxLicences
        .fromPom(
          "Play Core Software Development Kit Terms of Service",
          "https://developer.android.com/guide/playcore/license",
        )?.id,
    )
  }

  @Test
  fun spdx_mpl_isWeakCopyleft() {
    assertEquals("MPL-2.0", SpdxLicences.fromPom("Mozilla Public License 2.0", null)?.id)
    assertEquals(Obligation.WeakCopyleft, SpdxLicences.byId("MPL-2.0")?.obligation)
  }

  @Test
  fun grouping_perTargetArtifacts_shareOneLibrary() {
    val ui = Coordinate("org.jetbrains.compose.ui", "ui-desktop", "1.12.2")
    val foundation = Coordinate("org.jetbrains.compose.foundation", "foundation-desktop", "1.12.2")

    assertEquals(Grouping.of(ui), Grouping.of(foundation))
    assertEquals("compose-multiplatform", Grouping.of(ui)?.id?.value)
  }

  @Test
  fun grouping_hotReload_isNotPartOfComposeMultiplatform() {
    val hotReload = Coordinate("org.jetbrains.compose.hot-reload", "hot-reload-runtime-api-jvm", "1.2.0")

    assertEquals("compose-hot-reload", Grouping.of(hotReload)?.id?.value)
  }

  @Test
  fun coordinate_targetSuffixes_areStrippedFromTheBaseArtifact() {
    assertEquals("okio", Coordinate("com.squareup.okio", "okio-jvm", "3").baseArtifact)
    assertEquals("runtime", Coordinate("androidx.compose.runtime", "runtime-desktop", "1").baseArtifact)
    assertEquals("core", Coordinate("dev.jordond.kodio", "core-iosarm64", "1").baseArtifact)
  }

  @Test
  fun catalog_libraries_listTheirModules() {
    val toml =
      """
      [versions]
      okio = "3"
      [libraries]
      okio = { module = "com.squareup.okio:okio", version.ref = "okio" }
      kermit = { module = "co.touchlab:kermit", version = "2.2.0" }
      [plugins]
      other = { module = "not:counted" }
      """.trimIndent()

    assertEquals(listOf("com.squareup.okio:okio", "co.touchlab:kermit"), catalogModules(toml))
  }

  @Test
  fun versions_comparison_isNumeric() {
    assertTrue(compareVersions("1.10.0", "1.9.0") > 0)
    assertTrue(compareVersions("0.7.1-0.6.x-compat", "0.7.0") > 0)
  }

  @Test
  fun overrides_wildcardCoordinate_coversItsGroup() {
    val overrides = OverrideFile(listOf(OverrideEntry(id = "x", coordinates = listOf("androidx.work:*"))))

    assertTrue(overrides.covers("androidx.work:work-runtime-ktx"))
    assertFalse(overrides.covers("androidx.workmanager:other"))
  }

  @Test
  fun overrides_ownerOfAPerTargetArtifact_isFoundByItsBaseArtifact() {
    val overrides =
      OverrideFile(listOf(OverrideEntry(id = "sqlite", coordinates = listOf("androidx.sqlite:sqlite-bundled"))))

    assertEquals("sqlite", overrides.owner(Coordinate("androidx.sqlite", "sqlite-bundled-android", "2.7.1"))?.id)
    assertNull(overrides.owner(Coordinate("androidx.sqlite", "sqlite", "2.7.1")))
  }

  @Test
  fun libraries_rendering_roundTrips() {
    val entry = LibraryEntry("bungee", "Bungee", null, "OFL-1.1", "SIL Open Font License 1.1", "bungee.txt", null)
    val phone = entry.copy(id = "jlayer", platforms = listOf("desktop"))

    assertEquals(listOf(entry, phone), parseLibraries(renderLibraries(listOf(entry, phone))))
  }

  @Test
  fun libraries_onEveryPlatform_omitThePlatformsField() {
    val entry = LibraryEntry("bungee", "Bungee", null, "OFL-1.1", "SIL Open Font License 1.1", "bungee.txt", null)

    assertFalse("platforms" in renderLibraries(listOf(entry)))
    assertNull(Platform.idsOf(Platform.entries.toSet()))
    assertEquals(listOf("android", "web"), Platform.idsOf(setOf(Platform.Web, Platform.Android)))
  }

  @Test
  fun graph_treeOutput_givesTheResolvedCoordinates() {
    val output =
      """
      Module shared
      │ - platforms = [android]
      ├─── shared:android:androidx.core:core:1.19.1
      │    ╰─── androidx.core:core:1.19.1
      │         ├─── androidx.annotation:annotation:1.10.0 -> 1.11.0 (*)
      │         ├─── com.google.guava:listenablefuture:1.0 -> 9999.0-empty-to-avoid-conflict-with-guava
      │         ╰─── org.jetbrains.kotlinx:kotlinx-coroutines-bom:1.11.0 (c)
      """.trimIndent()

    assertEquals(
      setOf(Coordinate("androidx.core", "core", "1.19.1"), Coordinate("androidx.annotation", "annotation", "1.11.0")),
      parseGraph(output),
    )
  }
}
