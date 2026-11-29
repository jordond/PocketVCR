package com.pocketvcr.feature.intro.ui

import androidx.compose.runtime.Immutable

@Immutable
internal sealed interface IntroAction {
  data object Next : IntroAction

  data object Skip : IntroAction

  data object Finish : IntroAction

  data object Back : IntroAction

  data class SetUsageCounts(
    val on: Boolean,
  ) : IntroAction
}
