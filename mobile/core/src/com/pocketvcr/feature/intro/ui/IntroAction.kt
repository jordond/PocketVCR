package com.pocketvcr.feature.intro.ui

import androidx.compose.runtime.Immutable
import com.pocketvcr.ui.navigation.AppNavigator

@Immutable
internal sealed interface IntroAction {
  data object Next : IntroAction

  data object Skip : IntroAction

  data object Finish : IntroAction

  data object Back : IntroAction

  /** The Usage counts switch on the last card. */
  data class SetUsageCounts(
    val on: Boolean,
  ) : IntroAction
}

internal object IntroPaging {
  private val LastPage = IntroCard.entries.lastIndex

  fun next(page: Int): Int = (page + 1).coerceAtMost(LastPage)

  fun previous(page: Int): Int = (page - 1).coerceAtLeast(0)
}

internal class IntroActions(
  private val model: IntroModel,
  private val navigator: AppNavigator,
  private val currentPage: () -> Int,
  private val scrollTo: (Int) -> Unit,
) {
  private var leaving = false

  fun handle(action: IntroAction) {
    when (action) {
      IntroAction.Next -> {
        scrollTo(IntroPaging.next(currentPage()))
      }
      IntroAction.Back -> {
        scrollTo(IntroPaging.previous(currentPage()))
      }
      is IntroAction.SetUsageCounts -> {
        model.setUsageCounts(action.on)
      }
      IntroAction.Skip, IntroAction.Finish -> {
        if (leaving) return
        leaving = true
        model.markSeen(completed = action == IntroAction.Finish, lastCard = currentPage())
        navigator.leaveIntro()
      }
    }
  }
}
