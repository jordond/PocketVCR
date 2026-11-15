package com.pocketvcr.core.domain.tape

import com.pocketvcr.core.domain.store.Pack

/**
 * How a tape's sleeve is printed: plain, or in a genre's colours. Each style has four sleeves,
 * and the tape's [Sleeve] says which, as it says the stripe of a plain one. A name is stored with
 * the tape, so it is never changed.
 */
enum class SleeveStyle(
  /** The pack the style comes in. */
  val pack: Pack,
) {
  Plain(Pack.PlainSleeves),
  Horror(Pack.HorrorSleeves),
  Action(Pack.ActionSleeves),
  Workout(Pack.WorkoutSleeves),
  Wedding(Pack.WeddingSleeves),
}

/**
 * A sticker for a tape's sleeve, six to a genre. A name is stored with the tape, so it is never
 * changed.
 */
enum class LabelSticker(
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
    /** A sleeve has room for this many. */
    const val MostOnATape = 2

    fun of(style: SleeveStyle): List<LabelSticker> = entries.filter { it.style == style }
  }
}
