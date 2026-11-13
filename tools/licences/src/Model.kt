package licences

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable

@JvmInline
internal value class LibraryId(
  val value: String,
) {
  init {
    require(Pattern.matches(value)) { "library id '$value' is not lowercase letters, digits and dashes" }
  }

  private companion object {
    val Pattern = Regex("[a-z0-9]+(-[a-z0-9]+)*")
  }
}

internal data class Coordinate(
  val group: String,
  val artifact: String,
  val version: String,
) {
  val module: String get() = "$group:$artifact"
  val baseArtifact: String get() = TargetSuffixes.fold(artifact) { name, suffix -> name.removeSuffix(suffix) }
}

private val TargetSuffixes =
  listOf(
    "-jvm",
    "-android",
    "-desktop",
    "-iosarm64",
    "-iossimulatorarm64",
    "-iosx64",
    "-uikitarm64",
    "-uikitsimarm64",
    "-wasm-js",
    "-wasmjs",
    "-js",
    "-native",
  )

internal enum class GraphScope(
  val option: String,
) {
  Runtime("runtime"),
  Compile("compile"),
}

// Native targets have no runtime graph: their klibs are linked from the compile graph.
internal enum class Platform(
  val id: String,
  val toolchainPlatform: String,
  val modules: List<String>,
  val scope: GraphScope,
) {
  Android("android", "android", listOf("androidApp", "shared"), GraphScope.Runtime),
  Ios("ios", "iosArm64", listOf("iosApp", "shared"), GraphScope.Compile),
  Desktop("desktop", "jvm", listOf("desktopApp", "shared"), GraphScope.Runtime),
  Web("web", "wasmJs", listOf("webApp", "shared"), GraphScope.Runtime),
  ;

  companion object {
    fun fromId(id: String): Platform? = entries.firstOrNull { it.id == id }

    fun idsOf(platforms: Set<Platform>): List<String>? =
      if (platforms.containsAll(entries)) null else entries.filter { it in platforms }.map { it.id }
  }
}

@OptIn(ExperimentalSerializationApi::class)
@Serializable
internal data class LibraryEntry(
  val id: String,
  val name: String,
  val version: String?,
  val licence: String,
  val licenceName: String,
  val text: String,
  val url: String?,
  @EncodeDefault(EncodeDefault.Mode.NEVER) val platforms: List<String>? = null,
)

internal class TextFile(
  val name: String,
  val content: String,
)

internal class Generated(
  val libraries: List<LibraryEntry>,
  val texts: List<TextFile>,
  val problems: List<String>,
) {
  fun files(): Map<String, String> =
    buildMap {
      put(LibrariesFile, renderLibraries(libraries))
      texts.forEach { put("$TextsDirectory/${it.name}", it.content) }
    }
}

internal const val LibrariesFile = "libraries.json"
internal const val TextsDirectory = "texts"
