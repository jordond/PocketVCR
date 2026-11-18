package com.pocketvcr

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val Resources = "composeResources"
private const val ValuesPrefix = "values"

/**
 * A backslash, and what follows it when Compose resources read the two as one character. They read
 * `\n`, `\t`, `\uXXXX` and `\\` and nothing else, unlike Android's own resources: `\'` and `\"`
 * are shown as they are written, backslash and all.
 */
private val Escape = Regex("""\\(\\|n|t|u[a-fA-F\d]{4})?""")

/** A triangle that iOS draws as a colour emoji unless the text presentation selector follows it. */
private val EmojiTriangle = Regex("""[\u25B6\u25C0](?!\\uFE0E|\uFE0E)""")

/** The backslashes in [text] that would be shown on screen, each with the character after it. */
private fun shownBackslashes(text: String): List<String> =
  Escape
    .findAll(text)
    .filter { it.groupValues[1].isEmpty() }
    .map { text.substring(it.range.first, minOf(it.range.first + 2, text.length)) }
    .toList()

class StringResourceEscapesTest {
  @Test
  fun shownBackslashes_ofTheEscapesComposeReads_isEmpty() {
    assertEquals(emptyList(), shownBackslashes("""It's "here"\n\tand \u00A0 and \\ too"""))
  }

  @Test
  fun shownBackslashes_ofAnEscapedQuote_namesIt() {
    assertEquals(listOf("""\'""", """\"""", """\@"""), shownBackslashes("""It\'s \"here" \@ \\"""))
  }

  @Test
  fun stringResources_haveNoBackslashThatWouldBeShown() {
    val files = valueFiles()
    assertTrue(files.any { it.name == "strings.xml" }, "the scan did not reach strings.xml")

    val offenders =
      files.flatMap { file ->
        file.readLines().flatMapIndexed { index, line ->
          shownBackslashes(line).map { "${file.parentFile.name}/${file.name}:${index + 1} $it" }
        }
      }

    assertEquals(emptyList(), offenders, "write the character itself: an apostrophe is ' and a quote is \"")
  }

  @Test
  fun stringResources_drawEveryTriangleAsText() {
    val offenders =
      valueFiles().flatMap { file ->
        file.readLines().flatMapIndexed { index, line ->
          EmojiTriangle.findAll(line).map { "${file.parentFile.name}/${file.name}:${index + 1} ${it.value}" }.toList()
        }
      }

    assertEquals(emptyList(), offenders, "follow the triangle with \\uFE0E, or iOS draws it as a colour emoji")
  }

  private fun valueFiles(): List<File> =
    File(coreModule, Resources)
      .listFiles { file -> file.isDirectory && file.name.startsWith(ValuesPrefix) }
      .orEmpty()
      .flatMap { values -> values.listFiles { file -> file.extension == "xml" }.orEmpty().toList() }
}
