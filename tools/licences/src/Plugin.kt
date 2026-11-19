package licences

import org.jetbrains.amper.plugins.Classpath
import org.jetbrains.amper.plugins.ExecutionAvoidance
import org.jetbrains.amper.plugins.Input
import org.jetbrains.amper.plugins.Output
import org.jetbrains.amper.plugins.TaskAction
import java.nio.file.Path
import kotlin.io.path.readText

private const val FixHint = "Run `kit kotlin do licences`, review the diff and commit it."

@TaskAction(executionAvoidance = ExecutionAvoidance.Disabled)
fun generate(
  @Input classpath: Classpath,
  @Input catalog: Path,
  @Input overrides: Path,
  @Input texts: Path,
  @Output output: Path,
) {
  val generated = compute(classpath, catalog, overrides, texts)
  failOnProblems(generated.problems)
  write(generated, output)
  println("licences: wrote ${generated.libraries.size} libraries and ${generated.texts.size} texts to $output")
}

@TaskAction(executionAvoidance = ExecutionAvoidance.Disabled)
fun verify(
  @Input classpath: Classpath,
  @Input catalog: Path,
  @Input overrides: Path,
  @Input texts: Path,
  @Input(inferTaskDependency = false) committed: Path,
) {
  val generated = compute(classpath, catalog, overrides, texts)
  failOnProblems(generated.problems)
  val differing = differences(generated, committed)
  check(differing.isEmpty()) {
    "The committed licence list is stale:\n" + differing.joinToString("\n") { "  - $it" } + "\n$FixHint"
  }
  println("licences: ${generated.libraries.size} libraries, the committed list is current")
}

private fun compute(
  classpath: Classpath,
  catalog: Path,
  overrides: Path,
  texts: Path,
): Generated {
  val repository = checkNotNull(repositoryRootOf(classpath.resolvedFiles)) { "the classpath has no Maven repository" }
  val source = ToolchainGraphSource(catalog.parent)
  return generate(
    GeneratorInput(
      graphs = Platform.entries.associateWith { parseGraph(source.read(it)) },
      repository = repository,
      textsDirectory = texts,
      overrides = readOverrides(overrides),
      catalogModules = catalogModules(catalog.readText()),
    ),
  )
}

private fun failOnProblems(problems: List<String>) {
  check(problems.isEmpty()) {
    "The licence list cannot be built:\n" + problems.joinToString("\n") { "  - $it" }
  }
}
