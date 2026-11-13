package licences

import java.nio.file.Path
import kotlin.io.path.name
import kotlin.io.path.pathString

private val TreeLine = Regex("""[├╰]─── (\S+)(?: -> (\S+))?(?: \((\*|c)\))?\s*$""")
private const val EmptyArtifactVersion = "9999.0-empty"

internal fun interface GraphSource {
  fun read(platform: Platform): String
}

internal fun parseGraph(output: String): Set<Coordinate> =
  output
    .lineSequence()
    .mapNotNull { TreeLine.find(it) }
    .filter { it.groupValues[3] != "c" }
    .mapNotNull { match ->
      val parts = match.groupValues[1].split(':')
      val version = match.groupValues[2].ifEmpty { parts.getOrNull(2).orEmpty() }
      if (parts.size == 3 && parts.all { it.isNotBlank() } && !version.startsWith(EmptyArtifactVersion)) {
        Coordinate(parts[0], parts[1], version)
      } else {
        null
      }
    }.toSet()

internal class ToolchainGraphSource(
  private val projectRoot: Path,
) : GraphSource {
  override fun read(platform: Platform): String {
    val command =
      buildList {
        add(projectRoot.resolve("kotlin").pathString)
        addAll(listOf("show", "dependencies", "--project-dir", projectRoot.pathString))
        platform.modules.forEach { addAll(listOf("-m", it)) }
        addAll(listOf("-p", platform.toolchainPlatform, "--scope", platform.scope.option))
      }
    val process = ProcessBuilder(command).redirectErrorStream(true).start()
    val output = process.inputStream.bufferedReader().readText()
    val exit = process.waitFor()
    check(exit == 0) { "${command.joinToString(" ")} exited with $exit:\n$output" }
    return output
  }
}

internal fun repositoryRootOf(jars: List<Path>): Path? =
  jars.firstNotNullOfOrNull { jar -> generateSequence(jar.parent) { it.parent }.firstOrNull { it.isRepositoryRoot() } }

internal fun Path.isRepositoryRoot(): Boolean = name == ".m2.cache" || (name == "repository" && parent?.name == ".m2")
