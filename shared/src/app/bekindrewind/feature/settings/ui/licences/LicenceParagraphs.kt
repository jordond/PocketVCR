package app.bekindrewind.feature.settings.ui.licences

private val BlankLines = Regex("""\n[ \t]*\n""")
private const val WrappedLineLength = 60

/**
 * Splits a licence text on blank lines. A block that reads as hard-wrapped prose is joined into one
 * paragraph; any other block (a heading, an address, a rule, an indented list) keeps its line breaks.
 */
internal fun licenceParagraphs(text: String): List<String> =
  text
    .replace("\r\n", "\n")
    .split(BlankLines)
    .map { block ->
      block
        .lines()
        .map { it.trimEnd() }
        .dropWhile { it.isBlank() }
        .dropLastWhile { it.isBlank() }
    }.filter { it.isNotEmpty() }
    .map { lines -> if (lines.looksLikeProse()) lines.joinToString(" ") { it.trim() } else lines.joinToString("\n") }

private fun List<String>.looksLikeProse(): Boolean =
  none { it.first().isWhitespace() || it.none(Char::isLetterOrDigit) } &&
    dropLast(1).all { it.length >= WrappedLineLength }
