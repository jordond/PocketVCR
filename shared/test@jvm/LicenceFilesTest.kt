package app.bekindrewind

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val SharedModule = "shared"
private const val LibrariesFileName = "libraries.json"
private const val TextsDirectoryName = "texts"
private val IdPattern = Regex("[a-z0-9]+(-[a-z0-9]+)*")
private val FontIds = listOf("bungee", "rubik", "permanent-marker", "share-tech-mono")
private const val PlatformsField = "platforms"
private val KnownPlatforms = setOf("android", "ios", "desktop", "web")
private val DesktopOnlyIds = listOf("jlayer", "logback", "jna", "dbus-java")
private const val ComposeRuntimeId = "compose-multiplatform"
private val IdField = Regex(""""id":\s*"([^"]*)"""")
private val TextField = Regex(""""text":\s*"([^"]*)"""")

class LicenceFilesTest {
  @Test
  fun licenceFiles_everyLibrary_hasAReadableText() {
    val texts = values(TextField)

    assertTrue(texts.isNotEmpty())
    texts.forEach { name ->
      val file = File(File(licencesDirectory(), TextsDirectoryName), name)
      assertTrue(file.isFile, "$name is not in $TextsDirectoryName")
      assertTrue(file.readText().isNotBlank(), "$name is empty")
    }
  }

  @Test
  fun licenceFiles_ids_areUniqueAndWellFormed() {
    val ids = values(IdField)

    assertTrue(ids.isNotEmpty())
    assertEquals(ids.size, ids.toSet().size, "duplicate ids in $LibrariesFileName")
    ids.forEach { assertTrue(IdPattern.matches(it), "'$it' is not lowercase letters, digits and dashes") }
  }

  @Test
  fun licenceFiles_fonts_areListed() {
    val ids = values(IdField)

    FontIds.forEach { assertTrue(it in ids, "$it is not in $LibrariesFileName") }
  }

  @Test
  fun licenceFiles_platforms_areKnownValues() {
    entries().forEach { (id, platforms) ->
      if (platforms != null) {
        assertTrue(platforms.isNotEmpty(), "$id has an empty $PlatformsField list")
        assertTrue(KnownPlatforms.containsAll(platforms), "$id has an unknown platform in $platforms")
        assertTrue(platforms.size < KnownPlatforms.size, "$id is on every platform, so it omits $PlatformsField")
      }
    }
  }

  @Test
  fun licenceFiles_desktopOnlyLibraries_areNotMarkedForPhones() {
    val byId = entries().toMap()

    DesktopOnlyIds.forEach { id ->
      assertTrue(id in byId, "$id is not in $LibrariesFileName")
      val platforms = requireNotNull(byId.getValue(id)) { "$id is on every platform" }
      assertTrue("android" !in platforms && "ios" !in platforms, "$id is marked for a phone: $platforms")
    }
  }

  @Test
  fun licenceFiles_everyPlatform_hasItsFontsAndComposeRuntime() {
    val byId = entries().toMap()

    KnownPlatforms.forEach { platform ->
      (FontIds + ComposeRuntimeId).forEach { id ->
        assertTrue(id in byId, "$id is not in $LibrariesFileName")
        val platforms = byId.getValue(id)
        assertTrue(platforms == null || platform in platforms, "$id is missing from $platform")
      }
    }
  }

  private fun entries(): List<Pair<String, List<String>?>> {
    val root = Json.parseToJsonElement(File(licencesDirectory(), LibrariesFileName).readText()).jsonObject
    return root.getValue("libraries").jsonArray.map { element ->
      val entry: JsonObject = element.jsonObject
      entry.getValue("id").jsonPrimitive.content to
        (entry[PlatformsField] as? JsonArray)?.map { it.jsonPrimitive.content }
    }
  }

  private fun values(field: Regex): List<String> =
    field.findAll(File(licencesDirectory(), LibrariesFileName).readText()).map { it.groupValues[1] }.toList()

  private fun licencesDirectory(): File {
    val start = File(System.getProperty("user.dir").orEmpty()).absoluteFile
    val module =
      generateSequence(start) { it.parentFile }
        .flatMap { sequenceOf(it, File(it, SharedModule)) }
        .firstOrNull { it.name == SharedModule && File(it, "module.yaml").isFile }
    requireNotNull(module) { "no $SharedModule module above $start" }
    return File(module, "composeResources/files/licences")
  }
}
