package com.pocketvcr.feature.intro.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class IntroPagingTest {
  @Test
  fun next_onFirstCard_goesToSecond() {
    assertEquals(1, IntroPaging.next(0))
  }

  @Test
  fun next_onLastCard_staysOnLast() {
    assertEquals(IntroCard.entries.lastIndex, IntroPaging.next(IntroCard.entries.lastIndex))
  }

  @Test
  fun previous_onSecondCard_goesToFirst() {
    assertEquals(0, IntroPaging.previous(1))
  }

  @Test
  fun previous_onFirstCard_staysOnFirst() {
    assertEquals(0, IntroPaging.previous(0))
  }
}
