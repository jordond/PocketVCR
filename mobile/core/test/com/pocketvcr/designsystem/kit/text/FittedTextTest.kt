package com.pocketvcr.designsystem.kit.text

import kotlin.test.Test
import kotlin.test.assertEquals

internal class FittedTextTest {
  @Test
  fun unbreakablePieces_hyphenatedWord_splitsAfterTheHyphen() {
    assertEquals(listOf("Mid-", "night"), "Mid-night".unbreakablePieces())
  }

  @Test
  fun unbreakablePieces_severalWords_keepsEachWordWhole() {
    assertEquals(listOf("Do", "not", "tape", "over"), "Do not  tape\nover".unbreakablePieces())
  }

  @Test
  fun unbreakablePieces_trailingHyphen_dropsNoLetters() {
    assertEquals(listOf("Re-", "run-"), "Re-run-".unbreakablePieces())
  }
}
