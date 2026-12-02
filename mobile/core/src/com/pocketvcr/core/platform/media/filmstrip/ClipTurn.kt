package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.model.tape.PictureTurn
import dev.jordond.filmstrip.edit.Composition
import dev.jordond.filmstrip.edit.compositionOf
import dev.jordond.filmstrip.effect.EffectSpec
import dev.jordond.filmstrip.effects.geometry.Flip
import dev.jordond.filmstrip.effects.geometry.Rotate
import dev.jordond.filmstrip.geometry.FlipAxis
import dev.jordond.filmstrip.media.MediaSource

private const val QuarterTurnDegrees = 90
private const val FullTurnDegrees = 360

/**
 * Turns and mirrors a video at clip scope. filmstrip runs a rotation before a flip and both before a
 * cut, whatever order they are given in, which is the order [PictureTurn] is stored in. Its rotation
 * runs counter-clockwise.
 */
internal fun PictureTurn.toEffects(): List<EffectSpec> =
  buildList {
    if (quarters != 0) add(Rotate(FullTurnDegrees - quarters * QuarterTurnDegrees))
    if (mirrored) add(Flip(FlipAxis.Horizontal))
  }

/**
 * Lays [source] alone, turned, for a still of the picture as the tape shows it.
 */
internal fun turnedClip(
  source: MediaSource,
  turn: PictureTurn,
): Composition = compositionOf { clip(source) { effects { addAll(turn.toEffects()) } } }
