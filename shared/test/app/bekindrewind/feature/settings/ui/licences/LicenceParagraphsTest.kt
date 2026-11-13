package app.bekindrewind.feature.settings.ui.licences

import kotlin.test.Test
import kotlin.test.assertEquals

private const val LongLine = "Permission is hereby granted, free of charge, to any person obtaining a copy"

class LicenceParagraphsTest {
  @Test
  fun paragraphs_wrappedProse_isJoined() {
    val text = "$LongLine\nof this software and associated files.\n\nSecond paragraph"

    assertEquals(
      listOf("$LongLine of this software and associated files.", "Second paragraph"),
      licenceParagraphs(text),
    )
  }

  @Test
  fun paragraphs_shortLines_keepTheirBreaks() {
    val text = "Apache Commons 1.2\nVersion 2.0\n1 Main Street\nSpringfield"

    assertEquals(listOf(text), licenceParagraphs(text))
  }

  @Test
  fun paragraphs_dashedRule_staysOnItsOwnLine() {
    val text = "$LongLine\n-----------------\nSECTION 1\n$LongLine"

    assertEquals(
      listOf("$LongLine\n-----------------\nSECTION 1\n$LongLine"),
      licenceParagraphs(text),
    )
  }

  @Test
  fun paragraphs_indentedBlock_keepsItsBreaks() {
    val text = "$LongLine\n  1. first item\n  2. second item"

    assertEquals(listOf(text), licenceParagraphs(text))
  }

  @Test
  fun paragraphs_blankLinesBetweenBlocks_splitThem() {
    assertEquals(listOf("One", "Two"), licenceParagraphs("One\n\n  \nTwo\n"))
  }
}
