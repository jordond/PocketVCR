package com.pocketvcr.feature.intro.ui

import com.pocketvcr.resources.Res
import com.pocketvcr.resources.intro_lets_go
import com.pocketvcr.resources.intro_next
import com.pocketvcr.resources.intro_pick_sentence
import com.pocketvcr.resources.intro_pick_ticker
import com.pocketvcr.resources.intro_pick_title
import com.pocketvcr.resources.intro_pop_sentence
import com.pocketvcr.resources.intro_pop_ticker
import com.pocketvcr.resources.intro_pop_title
import com.pocketvcr.resources.intro_take_sentence
import com.pocketvcr.resources.intro_take_ticker
import com.pocketvcr.resources.intro_take_title
import org.jetbrains.compose.resources.StringResource

internal enum class IntroGround {
  Yellow,
  Magenta,
  Ink,
}

internal enum class IntroCard(
  val title: StringResource,
  val sentence: StringResource,
  val ticker: StringResource,
  val button: StringResource,
  val ground: IntroGround,
) {
  PickVideo(
    title = Res.string.intro_pick_title,
    sentence = Res.string.intro_pick_sentence,
    ticker = Res.string.intro_pick_ticker,
    button = Res.string.intro_next,
    ground = IntroGround.Yellow,
  ),
  PopItIn(
    title = Res.string.intro_pop_title,
    sentence = Res.string.intro_pop_sentence,
    ticker = Res.string.intro_pop_ticker,
    button = Res.string.intro_next,
    ground = IntroGround.Magenta,
  ),
  MakeACopy(
    title = Res.string.intro_take_title,
    sentence = Res.string.intro_take_sentence,
    ticker = Res.string.intro_take_ticker,
    button = Res.string.intro_lets_go,
    ground = IntroGround.Ink,
  ),
  ;

  val canSkip: Boolean get() = this != entries.last()
}
