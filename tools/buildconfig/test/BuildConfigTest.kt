package buildconfig

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class BuildConfigTest {
  @Test
  fun render_noValues_givesEveryPropertyBlank() {
    val text = render(emptyMap())

    BuildValue.entries.forEach { assertContains(text, "const val ${it.property}: String = \"\"") }
  }

  @Test
  fun render_aValue_putsItInItsProperty() {
    val text = render(mapOf(BuildValue.ApiUrl to "https://api.example.com"))

    assertContains(text, "const val ApiUrl: String = \"https://api.example.com\"")
  }

  @Test
  fun escape_quotesBackslashesDollarsAndNewlines_areEscaped() {
    assertEquals("a\\\"b\\\\c\\\$d\\ne", escape("a\"b\\c\$d\ne"))
  }
}
