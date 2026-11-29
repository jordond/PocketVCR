package com.pocketvcr.core.model.tape.sleeve

import com.pocketvcr.core.model.store.Pack

/**
 * A style prints a sleeve plain or in a genre's colours. Each has four sleeves, and the tape's [Sleeve] says
 * which, as it says the stripe of a plain one. A name is stored with the tape: never change one.
 */
internal enum class SleeveStyle(
  val pack: Pack,
) {
  Plain(Pack.PlainSleeves),
  Horror(Pack.HorrorSleeves),
  Action(Pack.ActionSleeves),
  Workout(Pack.WorkoutSleeves),
  Wedding(Pack.WeddingSleeves),
}

/**
 * Stickers come six to a genre. A name is stored with the tape: never change one.
 */
internal enum class LabelSticker(
  val style: SleeveStyle,
) {
  DontWatchAlone(SleeveStyle.Horror),
  Midnight(SleeveStyle.Horror),
  Scary(SleeveStyle.Horror),
  LightsOff(SleeveStyle.Horror),
  DoNotTapeOver(SleeveStyle.Horror),
  SleepTight(SleeveStyle.Horror),

  NonStop(SleeveStyle.Action),
  Boom(SleeveStyle.Action),
  DirectorsCut(SleeveStyle.Action),
  NoStuntDouble(SleeveStyle.Action),
  Uncut(SleeveStyle.Action),
  PartTwo(SleeveStyle.Action),

  FeelTheBurn(SleeveStyle.Workout),
  ThirtyMinutes(SleeveStyle.Workout),
  NoPainNoGain(SleeveStyle.Workout),
  LegDay(SleeveStyle.Workout),
  SweatItOut(SleeveStyle.Workout),
  PersonalBest(SleeveStyle.Workout),

  JustMarried(SleeveStyle.Wedding),
  KeepForever(SleeveStyle.Wedding),
  FirstDance(SleeveStyle.Wedding),
  TheSpeeches(SleeveStyle.Wedding),
  HappyTears(SleeveStyle.Wedding),
  TheBigDay(SleeveStyle.Wedding),
  ;

  companion object {
    const val MostOnATape = 2

    fun of(style: SleeveStyle): List<LabelSticker> = entries.filter { it.style == style }
  }
}
