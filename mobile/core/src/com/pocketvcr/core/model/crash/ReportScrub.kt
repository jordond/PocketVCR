package com.pocketvcr.core.model.crash

/**
 * Takes file names out of text a report carries. Every `content://` or `file://` URI and every
 * absolute path becomes `<file>` with the extension kept, so `/storage/emulated/0/DCIM/Our trip.mp4`
 * reads `<file>.mp4` (a name with a space keeps only what follows it). Tape names and label text are
 * never logged, so this is a safety net for what a platform or library puts in an exception message.
 */
internal object ReportScrub {
  // A match never ends on sentence punctuation, so "failed: /a/b.mp4." keeps its full stop.
  private val uri = Regex("""\b(?:content|file)://[^\s"'<>()\[\]]*[^\s"'<>()\[\].,;:!?]""")

  // Two segments at least, so a lone "/" or "1/2" is left alone.
  private val path = Regex("""(?<![\w.:/~])/(?:[^\s/"'<>()\[\]:]+/)+[^\s/"'<>()\[\]:]*[^\s/"'<>()\[\]:.,;!?]""")

  private val extension = Regex("""[A-Za-z0-9]{1,5}""")

  fun text(value: String): String = value.replace(uri, ::file).replace(path, ::file)

  private fun file(match: MatchResult): String {
    val name = match.value.substringAfterLast('/')
    val ext = name.substringAfterLast('.', "")
    return if (ext.isNotEmpty() && extension.matches(ext)) "<file>.$ext" else "<file>"
  }
}
