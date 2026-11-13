package licences

import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText

internal class GeneratorInput(
  val graphs: Map<Platform, Set<Coordinate>>,
  val repository: Path,
  val textsDirectory: Path,
  val overrides: OverrideFile,
  val catalogModules: List<String>,
)

private class Member(
  val coordinate: Coordinate,
  val pom: PomInfo,
  val platforms: Set<Platform>,
)

private class Draft(
  val id: LibraryId,
  var name: String?,
  var version: String?,
  var licence: Spdx?,
  var textName: String?,
  var url: String?,
  var holder: String?,
  var notice: String? = null,
  val platforms: MutableSet<Platform> = mutableSetOf(),
  val modules: MutableSet<String> = mutableSetOf(),
  val issues: MutableList<String> = mutableListOf(),
)

internal fun generate(input: GeneratorInput): Generated {
  val problems = mutableListOf<String>()
  val reader = PomReader()
  val platformsOf = linkedMapOf<Coordinate, MutableSet<Platform>>()
  input.graphs.forEach { (platform, coordinates) ->
    coordinates.forEach { platformsOf.getOrPut(it) { mutableSetOf() } += platform }
  }
  val members =
    platformsOf.mapNotNull { (coordinate, platforms) ->
      member(coordinate, platforms, input.repository, reader, problems)
    }
  val drafts = draftsOf(members, input.overrides)
  input.overrides.libraries.forEach { applyOverride(drafts, it, problems) }
  drafts.values.forEach { problems += it.issues }
  checkCatalog(input, members, problems)

  val texts = linkedMapOf<String, TextFile>()
  val entries =
    drafts.values.mapNotNull { draft ->
      val licence = draft.licence
      val name = draft.name
      if (licence == null || name == null) {
        problems +=
          "${draft.id.value} (${draft.modules.joinToString()}) has no licence in its POM and no entry in overrides.json"
        return@mapNotNull null
      }
      val text = textOf(draft, licence, input.textsDirectory, problems) ?: return@mapNotNull null
      if (texts.getOrPut(text.name) { text }.content != text.content) {
        problems += "${draft.id.value}: ${text.name} would hold a different text from another library"
      }
      if (draft.platforms.isEmpty()) {
        problems += "${draft.id.value} is on no platform: it needs \"platforms\" in overrides.json"
      }
      LibraryEntry(
        draft.id.value,
        name,
        draft.version,
        licence.id,
        licence.name,
        text.name,
        draft.url,
        Platform.idsOf(draft.platforms),
      )
    }
  val sorted = entries.sortedWith(compareBy({ it.name.lowercase() }, { it.id }))
  return Generated(sorted, texts.values.sortedBy { it.name }, problems)
}

private fun member(
  coordinate: Coordinate,
  platforms: Set<Platform>,
  repository: Path,
  reader: PomReader,
  problems: MutableList<String>,
): Member? {
  val groupDirectory = coordinate.group.split('.').fold(repository) { dir, part -> dir.resolve(part) }
  val pomFile =
    groupDirectory
      .resolve(coordinate.artifact)
      .resolve(coordinate.version)
      .resolve("${coordinate.artifact}-${coordinate.version}.pom")
  if (!pomFile.exists()) {
    problems += "${coordinate.module}:${coordinate.version} has no POM in $repository"
    return null
  }
  var info = reader.read(pomFile)
  if (info.licences.isEmpty() && coordinate.baseArtifact != coordinate.artifact) {
    val basePom =
      groupDirectory
        .resolve(coordinate.baseArtifact)
        .resolve(coordinate.version)
        .resolve("${coordinate.baseArtifact}-${coordinate.version}.pom")
    if (basePom.exists()) info = reader.read(basePom)
  }
  return Member(coordinate, info, platforms)
}

private fun draftsOf(
  members: List<Member>,
  overrides: OverrideFile,
): MutableMap<LibraryId, Draft> {
  val drafts = linkedMapOf<LibraryId, Draft>()
  members.groupBy { libraryIdOf(it.coordinate, overrides) }.forEach { (id, list) ->
    drafts[id] = draftOf(id, list, overrides)
  }
  return drafts
}

private fun libraryIdOf(
  coordinate: Coordinate,
  overrides: OverrideFile,
): LibraryId =
  overrides.owner(coordinate)?.let { LibraryId(it.id) }
    ?: Grouping.of(coordinate)?.id
    ?: LibraryId(Grouping.fallbackId(coordinate))

private fun draftOf(
  id: LibraryId,
  list: List<Member>,
  overrides: OverrideFile,
): Draft {
  val sorted = list.sortedBy { it.coordinate.artifact }
  val table = Grouping.of(sorted.first().coordinate)
  val issues = mutableListOf<String>()
  val mavenGroups = list.map { it.coordinate.group }.toSet()
  val owned = overrides.libraries.any { it.id == id.value && it.coordinates.isNotEmpty() }
  if (table == null && !owned && mavenGroups.size > 1) {
    issues +=
      "library id ${id.value} is shared by the Maven groups ${mavenGroups.joinToString()}: add a rule in Grouping.kt"
  }
  val licences = sorted.mapNotNull { memberLicence(it, issues) }.toSet()
  if (licences.size > 1) {
    val found = licences.joinToString { it.id }
    issues += "${id.value} mixes licences $found: split it in Grouping.kt or give it a licence in overrides.json"
  }
  val representative = sorted.firstOrNull { it.coordinate.artifact == it.coordinate.baseArtifact } ?: sorted.first()
  return Draft(
    id = id,
    name = table?.name ?: representative.pom.name ?: representative.coordinate.baseArtifact,
    version = list.map { it.coordinate.version }.reduce { a, b -> if (compareVersions(a, b) >= 0) a else b },
    licence = licences.firstOrNull(),
    textName = null,
    url = sorted.firstNotNullOfOrNull { it.pom.url },
    holder = sorted.firstNotNullOfOrNull { it.pom.holder },
    platforms = list.flatMapTo(mutableSetOf()) { it.platforms },
    modules = list.map { it.coordinate.module }.toMutableSet(),
    issues = issues,
  )
}

private fun memberLicence(
  member: Member,
  issues: MutableList<String>,
): Spdx? {
  val recognised = member.pom.licences.mapNotNull { SpdxLicences.fromPom(it.name, it.url) }
  if (recognised.isEmpty() && member.pom.licences.isNotEmpty()) {
    val described = member.pom.licences.joinToString { "'${it.name} ${it.url}'" }
    issues +=
      "${member.coordinate.module} declares a licence this tool does not know ($described): add it to Spdx.kt or an override (an LGPL needs a stated version)"
  }
  return SpdxLicences.choose(recognised)
}

private fun applyOverride(
  drafts: MutableMap<LibraryId, Draft>,
  entry: OverrideEntry,
  problems: MutableList<String>,
) {
  val id = LibraryId(entry.id)
  val licence =
    entry.licence?.let {
      SpdxLicences.byId(it)
        ?: run {
          problems += "override ${entry.id}: unknown licence ${entry.licence}"
          null
        }
    }
  val draft = drafts.getOrPut(id) { Draft(id, null, null, null, null, null, null) }
  val resolved = draft.version
  val pinned = entry.version
  if (pinned != null && resolved != null && pinned != resolved) {
    problems += "override ${entry.id} pins version $pinned but the resolved graph has $resolved: remove the pin"
  }
  applyPlatforms(draft, entry, problems)
  entry.name?.let { draft.name = it }
  entry.version?.let { draft.version = it }
  entry.notice?.let { draft.notice = it }
  licence?.let {
    draft.licence = it
    draft.issues.clear()
  }
  entry.text?.let { draft.textName = it }
  entry.url?.let { draft.url = it }
  entry.copyright?.let { draft.holder = it }
  draft.modules += entry.coordinates
}

private fun applyPlatforms(
  draft: Draft,
  entry: OverrideEntry,
  problems: MutableList<String>,
) {
  val decided =
    entry.platforms.mapNotNull { id ->
      Platform.fromId(id).also { if (it == null) problems += "override ${entry.id}: unknown platform $id" }
    }
  if (decided.isEmpty()) return
  if (draft.platforms.isNotEmpty()) {
    val resolved = draft.platforms.joinToString { it.id }
    problems += "override ${entry.id} lists platforms, but the resolved graph already puts it on $resolved"
  }
  draft.platforms += decided
}

private fun textOf(
  draft: Draft,
  licence: Spdx,
  directory: Path,
  problems: MutableList<String>,
): TextFile? {
  val explicit = draft.textName
  val source = explicit ?: licence.textFile
  val file = directory.resolve(source)
  if (!file.exists()) {
    problems += "${draft.id.value}: the licence text tools/licences/texts/$source does not exist"
    return null
  }
  val content = file.readText()
  val notice = draft.notice
  if (explicit != null) {
    if (notice != null) problems += "${draft.id.value}: a notice cannot be added to the text file $explicit"
    return TextFile(source, content)
  }
  val perLibraryName = "${licence.textFile.removeSuffix(".txt")}-${draft.id.value}.txt"
  if (notice != null) return TextFile(perLibraryName, "$notice\n\n$content")
  if (!licence.perLibraryText) return TextFile(source, content)
  val holder = draft.holder ?: "The ${draft.name} authors"
  return TextFile(perLibraryName, content.replace(SpdxLicences.CopyrightMarker, holder))
}

private fun checkCatalog(
  input: GeneratorInput,
  members: List<Member>,
  problems: MutableList<String>,
) {
  val resolved = members.map { it.coordinate.group to it.coordinate.baseArtifact }.toSet()
  input.catalogModules.forEach { module ->
    val coordinate = Coordinate(module.substringBefore(':'), module.substringAfter(':'), "")
    val covered = (coordinate.group to coordinate.baseArtifact) in resolved || input.overrides.covers(module)
    if (!covered) {
      problems +=
        "libs.versions.toml lists $module, which is not resolved on any platform and not in overrides.json"
    }
  }
}

internal fun compareVersions(
  left: String,
  right: String,
): Int {
  val a = left.split(Regex("[^0-9]+")).filter { it.isNotEmpty() }.map { it.toLongOrNull() ?: 0L }
  val b = right.split(Regex("[^0-9]+")).filter { it.isNotEmpty() }.map { it.toLongOrNull() ?: 0L }
  for (index in 0 until maxOf(a.size, b.size)) {
    val diff = a.getOrElse(index) { 0L }.compareTo(b.getOrElse(index) { 0L })
    if (diff != 0) return diff
  }
  return left.compareTo(right)
}
