package licences

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal class LibraryList(
  val libraries: List<LibraryEntry>,
)

@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
private val Format =
  Json {
    prettyPrint = true
    prettyPrintIndent = "  "
    explicitNulls = true
    encodeDefaults = true
  }

internal fun renderLibraries(libraries: List<LibraryEntry>): String =
  Format.encodeToString(LibraryList.serializer(), LibraryList(libraries)) + "\n"

internal fun parseLibraries(json: String): List<LibraryEntry> =
  Format.decodeFromString(LibraryList.serializer(), json).libraries
