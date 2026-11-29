package licences

internal enum class Obligation {
  None,
  WeakCopyleft,
}

internal data class Spdx(
  val id: String,
  val name: String,
  val textFile: String,
  val perLibraryText: Boolean,
  val obligation: Obligation,
  private val matcher: ((String) -> Boolean)?,
) {
  fun matches(description: String): Boolean = matcher?.invoke(description) == true
}

private fun spdx(
  id: String,
  name: String,
  textFile: String,
  perLibraryText: Boolean,
  pattern: String?,
  obligation: Obligation = Obligation.None,
) = Spdx(
  id,
  name,
  textFile,
  perLibraryText,
  obligation,
  pattern?.let {
    containing(Regex(it, RegexOption.IGNORE_CASE))
  },
)

private fun containing(regex: Regex): (String) -> Boolean = { regex.containsMatchIn(it) }

private val LgplVersion =
  Regex(
    """(?:lgpl|lesser general public license|library general public license)[^0-9]{0,24}(\d(?:\.\d)?)""",
    RegexOption.IGNORE_CASE,
  )
private val OrLater = Regex("""or[ _-]*later|any later|\d\+""", RegexOption.IGNORE_CASE)

private fun lgpl(
  version: String,
  orLater: Boolean,
): (String) -> Boolean =
  { description ->
    val stated = LgplVersion.find(description)?.groupValues?.get(1)
    stated != null &&
      stated.removeSuffix(".0") == version.removeSuffix(".0") &&
      OrLater.containsMatchIn(description) == orLater
  }

private fun lgplSpdx(
  id: String,
  name: String,
  textFile: String,
  version: String,
  orLater: Boolean,
) = Spdx(id, name, textFile, false, Obligation.WeakCopyleft, lgpl(version, orLater))

internal object SpdxLicences {
  const val CopyrightMarker = "<copyright holders>"

  // A dual-licensed artifact is listed under one of its licences: the lowest Obligation wins, and the order of this
  // list breaks a tie. An LGPL with no stated version, or one this list has no row for, matches nothing.
  val all: List<Spdx> =
    listOf(
      spdx(
        "Apache-2.0",
        "Apache License 2.0",
        "apache-2.0.txt",
        false,
        """apache.*(2\.0|version 2)|licenses/license-2\.0""",
      ),
      spdx("MIT", "MIT License", "mit.txt", true, """\bmit\b|opensource\.org/licenses/mit"""),
      spdx(
        "BSD-3-Clause",
        "BSD 3-Clause License",
        "bsd-3-clause.txt",
        true,
        """bsd.?3|3.clause|new bsd|modified bsd""",
      ),
      spdx("BSD-2-Clause", "BSD 2-Clause License", "bsd-2-clause.txt", true, """bsd.?2|2.clause|simplified bsd"""),
      spdx("ISC", "ISC License", "isc.txt", true, """\bisc\b"""),
      spdx("CC0-1.0", "CC0 1.0 Universal", "cc0-1.0.txt", false, """cc0|publicdomain/zero"""),
      spdx("OFL-1.1", "SIL Open Font License 1.1", "ofl-1.1.txt", true, """\bofl\b|open font"""),
      spdx("Zlib", "zlib License", "zlib.txt", false, null),
      spdx("libpng-2.0", "PNG Reference Library License 2", "libpng.txt", false, null),
      spdx("Unicode-3.0", "Unicode License v3", "unicode-3.0.txt", false, null),
      spdx("FTL", "FreeType Project License", "freetype-ftl.txt", false, null),
      spdx(
        "IJG AND BSD-3-Clause AND Zlib",
        "IJG, BSD 3-Clause and zlib licences",
        "libjpeg-turbo.txt",
        false,
        null,
      ),
      spdx("blessing", "SQLite blessing (public domain)", "blessing.txt", false, null),
      // The app's own licence. No POM names it: only the app's entry in overrides.json uses it, with the text of the
      // repository's LICENSE (tools/licences/texts/pocketvcr-gpl-3.0-or-later.txt).
      spdx(
        "GPL-3.0-or-later",
        "GNU General Public License 3.0 or later",
        "pocketvcr-gpl-3.0-or-later.txt",
        false,
        null,
      ),
      spdx(
        "MPL-2.0",
        "Mozilla Public License 2.0",
        "mpl-2.0.txt",
        false,
        """\bmpl[ _-]?2\.0|mozilla public license.{0,16}2\.0""",
        Obligation.WeakCopyleft,
      ),
      lgplSpdx("LGPL-2.1-or-later", "GNU Lesser General Public License 2.1 or later", "lgpl-2.1.txt", "2.1", true),
      lgplSpdx("LGPL-2.1-only", "GNU Lesser General Public License 2.1", "lgpl-2.1.txt", "2.1", false),
      lgplSpdx("LGPL-2.0-or-later", "GNU Library General Public License 2 or later", "lgpl-2.0.txt", "2", true),
      // Not an open-source licence and not in the SPDX list: the terms Google's Play libraries are distributed under.
      spdx(
        "LicenseRef-Android-SDK",
        "Android Software Development Kit License",
        "android-sdk.txt",
        false,
        """android software development kit licen[sc]e|developer\.android\.com/studio/terms""",
      ),
      // The same, for the Play Core libraries (in-app review). The text is the one the library's AAR ships.
      spdx(
        "LicenseRef-Play-Core-SDK",
        "Play Core Software Development Kit Terms of Service",
        "play-core-sdk.txt",
        false,
        """play core software development kit|developer\.android\.com/guide/playcore/license""",
      ),
    )

  fun byId(id: String): Spdx? = all.firstOrNull { it.id == id }

  fun fromPom(
    name: String?,
    url: String?,
  ): Spdx? {
    val description = "${name.orEmpty()} ${url.orEmpty()}"
    return all.firstOrNull { it.matches(description) }
  }

  fun choose(candidates: Collection<Spdx>): Spdx? =
    all.filter { it in candidates }.minByOrNull { it.obligation.ordinal }
}
