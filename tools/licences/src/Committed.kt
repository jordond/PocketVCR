package licences

import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteIfExists
import kotlin.io.path.exists
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText
import kotlin.io.path.writeText

internal fun write(
  generated: Generated,
  output: Path,
) {
  val texts = output.resolve(TextsDirectory)
  texts.createDirectories()
  texts.listDirectoryEntries().forEach { it.deleteIfExists() }
  generated.files().forEach { (relative, content) -> output.resolve(relative).writeText(content) }
}

internal fun differences(
  generated: Generated,
  committed: Path,
): List<String> {
  val file = committed.resolve(LibrariesFile)
  if (!file.exists()) return listOf("$LibrariesFile is missing")
  val found = mutableListOf<String>()
  val expected = generated.libraries.associateBy { it.id }
  val actual = parseLibraries(file.readText()).associateBy { it.id }
  (expected.keys - actual.keys).sorted().forEach { found += "library '$it' is missing from $LibrariesFile" }
  (actual.keys - expected.keys).sorted().forEach {
    found +=
      "library '$it' is in $LibrariesFile but is no longer resolved"
  }
  expected.keys.intersect(actual.keys).sorted().forEach { id ->
    if (expected.getValue(id) != actual.getValue(id)) {
      found += "library '$id' differs: committed ${actual.getValue(id)}, generated ${expected.getValue(id)}"
    }
  }
  if (found.isEmpty() && file.readText() != generated.files().getValue(LibrariesFile)) {
    found += "$LibrariesFile has the right libraries but is not formatted as the generator writes it"
  }
  found += textDifferences(generated, committed.resolve(TextsDirectory))
  return found
}

private fun textDifferences(
  generated: Generated,
  directory: Path,
): List<String> {
  val actual = if (directory.exists()) directory.listDirectoryEntries().associate { it.name to it } else emptyMap()
  val expected = generated.texts.associateBy { it.name }
  val found = mutableListOf<String>()
  (expected.keys - actual.keys).sorted().forEach { found += "$TextsDirectory/$it is missing" }
  (actual.keys - expected.keys).sorted().forEach { found += "$TextsDirectory/$it is not referenced by any library" }
  expected.keys.intersect(actual.keys).sorted().forEach {
    if (actual.getValue(it).readText() !=
      expected.getValue(it).content
    ) {
      found += "$TextsDirectory/$it differs from the generated text"
    }
  }
  return found
}
