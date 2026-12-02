package com.pocketvcr.core.platform.media.pictures

import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.platform.storage.FileExtensions
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * Names a picture by its part, moment and height, so a picture of an older trim, or one made smaller by an older
 * version of the app, is never found for a new one.
 */
internal object PartPictureNames {
  /**
   * Fills a block of the tape's strip on a dense screen.
   */
  const val HeightPx = 240

  private const val HeightMark = "h$HeightPx"
  private const val Separator = '@'
  private const val Extension = ".${FileExtensions.Jpeg}"
  private const val AsideSuffix = ".aside"

  fun of(part: TapePart): String = prefix(part.id) + part.labelMoment.inWholeMilliseconds + HeightMark + Extension

  /**
   * Names [writer]'s file until it is whole. Each make is its own writer, so two makes of one picture
   * never write, move or discard each other's file. Ends in the picture's extension, which the encoder
   * reads the format from.
   */
  fun asideOf(
    part: TapePart,
    writer: String,
  ): String =
    prefix(part.id) + part.labelMoment.inWholeMilliseconds + HeightMark + '.' + writer + AsideSuffix + Extension

  @OptIn(ExperimentalUuidApi::class)
  fun newWriter(): String = Uuid.random().toHexString()

  /**
   * Also true for a picture left half written when the app stopped.
   */
  fun isAside(name: String): Boolean = name.endsWith(AsideSuffix + Extension)

  fun isOf(
    name: String,
    part: PartId,
  ): Boolean = partOf(name) == part

  fun partOf(name: String): PartId? =
    name
      .takeIf { it.endsWith(Extension) && Separator in it }
      ?.substringBeforeLast(Separator)
      ?.let(::PartId)

  private fun prefix(part: PartId) = part.value + Separator
}
