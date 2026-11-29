package com.pocketvcr.feature.intro.ui

internal object IntroPaging {
  private val LastPage = IntroCard.entries.lastIndex

  fun next(page: Int): Int = (page + 1).coerceAtMost(LastPage)

  fun previous(page: Int): Int = (page - 1).coerceAtLeast(0)
}
