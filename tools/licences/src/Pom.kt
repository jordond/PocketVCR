package licences

import org.w3c.dom.Element
import org.w3c.dom.Node
import java.nio.file.Path
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.io.path.exists
import kotlin.io.path.inputStream

internal data class PomLicence(
  val name: String?,
  val url: String?,
)

internal data class PomInfo(
  val name: String?,
  val url: String?,
  val licences: List<PomLicence>,
  val holder: String?,
)

private data class RawPom(
  val group: String?,
  val artifact: String,
  val version: String?,
  val name: String?,
  val url: String?,
  val licences: List<PomLicence>,
  val organization: String?,
  val developers: List<String>,
  val parent: Coordinate?,
)

internal class PomReader {
  fun read(pom: Path): PomInfo {
    val chain =
      generateSequence(readRaw(pom) to pom) { (raw, file) ->
        val parent = raw.parent ?: return@generateSequence null
        val parentFile = sibling(file, raw, parent)
        if (parentFile.exists()) readRaw(parentFile) to parentFile else null
      }.map { it.first }.toList()
    val own = chain.first()
    return PomInfo(
      name = own.name,
      url = chain.firstNotNullOfOrNull { it.url },
      licences = chain.firstOrNull { it.licences.isNotEmpty() }?.licences.orEmpty(),
      holder =
        chain.firstNotNullOfOrNull { it.organization } ?: own.developers.takeIf { it.isNotEmpty() }?.joinToString(),
    )
  }

  private fun sibling(
    file: Path,
    raw: RawPom,
    parent: Coordinate,
  ): Path {
    val ownGroup = raw.group ?: parent.group
    val repositoryRoot = generateSequence(file.parent) { it.parent }.drop(ownGroup.split('.').size + 2).first()
    val groupDirectory = parent.group.split('.').fold(repositoryRoot) { dir, part -> dir.resolve(part) }
    return groupDirectory
      .resolve(
        parent.artifact,
      ).resolve(parent.version)
      .resolve("${parent.artifact}-${parent.version}.pom")
  }

  private fun readRaw(pom: Path): RawPom {
    val factory = DocumentBuilderFactory.newInstance()
    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
    val root = pom.inputStream().use { factory.newDocumentBuilder().parse(it).documentElement }
    val parentElement = root.child("parent")
    val parent =
      parentElement?.let {
        val group = it.text("groupId")
        val artifact = it.text("artifactId")
        val version = it.text("version")
        if (group != null && artifact != null && version != null) Coordinate(group, artifact, version) else null
      }
    val group = root.text("groupId") ?: parent?.group
    val artifact = root.text("artifactId").orEmpty()
    val version = root.text("version") ?: parent?.version

    fun expand(value: String?): String? {
      val text =
        value
          ?.replace("\${project.groupId}", group.orEmpty())
          ?.replace("\${project.artifactId}", artifact)
          ?.replace("\${project.version}", version.orEmpty())
          ?.replace("\${pom.groupId}", group.orEmpty())
          ?.trim()
      return text?.takeIf { it.isNotEmpty() && !it.contains("\${") }
    }
    val licences =
      root.child("licenses")?.children("license").orEmpty().map {
        PomLicence(expand(it.text("name")), expand(it.text("url")))
      }
    val developers =
      root
        .child("developers")
        ?.children("developer")
        .orEmpty()
        .mapNotNull { expand(it.text("name")) }
    return RawPom(
      group = group,
      artifact = artifact,
      version = version,
      name = expand(root.text("name")),
      url = expand(root.text("url")),
      licences = licences,
      organization = expand(root.child("organization")?.text("name")),
      developers = developers,
      parent = parent,
    )
  }
}

private fun Element.children(name: String): List<Element> =
  (0 until childNodes.length)
    .map { childNodes.item(it) }
    .filter { it.nodeType == Node.ELEMENT_NODE && it.nodeName.substringAfter(':') == name }
    .map { it as Element }

private fun Element.child(name: String): Element? = children(name).firstOrNull()

private fun Element.text(name: String): String? = child(name)?.textContent
