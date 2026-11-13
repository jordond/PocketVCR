package licences

private val ModulePattern = Regex("""module\s*=\s*"([^":]+:[^"]+)"""")

internal fun catalogModules(toml: String): List<String> {
  val libraries =
    toml
      .lineSequence()
      .dropWhile { it.trim() != "[libraries]" }
      .drop(1)
      .takeWhile { !it.trim().startsWith("[") }
  return libraries.mapNotNull { ModulePattern.find(it)?.groupValues?.get(1) }.toList()
}
