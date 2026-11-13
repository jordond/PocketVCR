package app.bekindrewind.feature.intro.ui

import app.bekindrewind.resources.Res
import app.bekindrewind.resources.intro_lets_go
import app.bekindrewind.resources.intro_next
import app.bekindrewind.resources.intro_pick_sentence
import app.bekindrewind.resources.intro_pick_title
import app.bekindrewind.resources.intro_pop_sentence
import app.bekindrewind.resources.intro_pop_title
import app.bekindrewind.resources.intro_take_sentence
import app.bekindrewind.resources.intro_take_title
import org.jetbrains.compose.resources.StringResource

internal enum class IntroGround {
  Yellow,
  Magenta,
  Ink,
}

internal enum class IntroCard(
  val title: StringResource,
  val sentence: StringResource,
  val button: StringResource,
  val ground: IntroGround,
) {
  PickVideo(Res.string.intro_pick_title, Res.string.intro_pick_sentence, Res.string.intro_next, IntroGround.Yellow),
  PopItIn(Res.string.intro_pop_title, Res.string.intro_pop_sentence, Res.string.intro_next, IntroGround.Magenta),
  TakeItHome(Res.string.intro_take_title, Res.string.intro_take_sentence, Res.string.intro_lets_go, IntroGround.Ink),
  ;

  val canSkip: Boolean get() = this != entries.last()
}
