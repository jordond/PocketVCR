package licences

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.nio.file.Path
import kotlin.io.path.readText

@Serializable
internal data class OverrideEntry(
  val id: String,
  val name: String? = null,
  val version: String? = null,
  val licence: String? = null,
  val text: String? = null,
  val url: String? = null,
  val copyright: String? = null,
  val coordinates: List<String> = emptyList(),
  val platforms: List<String> = emptyList(),
  val notice: String? = null,
  val source: String? = null,
  val note: String? = null,
)

@Serializable
internal data class OverrideFile(
  val libraries: List<OverrideEntry> = emptyList(),
  val notShipped: Map<String, String> = emptyMap(),
)

internal fun readOverrides(file: Path): OverrideFile = Json.decodeFromString(OverrideFile.serializer(), file.readText())

internal fun OverrideFile.owner(coordinate: Coordinate): OverrideEntry? =
  libraries.firstOrNull { entry ->
    entry.coordinates.any {
      it.matchesModule(coordinate.module) ||
        it.matchesModule("${coordinate.group}:${coordinate.baseArtifact}")
    }
  }

internal fun OverrideFile.covers(module: String): Boolean =
  module in notShipped || libraries.any { entry -> entry.coordinates.any { it.matchesModule(module) } }

private fun String.matchesModule(module: String): Boolean =
  if (endsWith(":*")) module.startsWith(removeSuffix("*")) else this == module
