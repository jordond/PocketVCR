package com.pocketvcr.core.platform.media

import com.pocketvcr.core.domain.tape.PartId
import com.pocketvcr.core.domain.tape.TapePart
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * The names the stored pictures of parts go by. A picture is named by its part and the moment it was
 * taken at, so a picture of an older trim is never found for a new one, however late it was made.
 */
internal object PartPictureNames {
  private const val Separator = '@'
  private const val Extension = ".jpg"
  private const val AsideSuffix = ".aside"

  fun of(part: TapePart): String = prefix(part.id) + part.labelMoment.inWholeMilliseconds + Extension

  /**
   * The name [writer] writes a picture of [part] under until it is whole. Each make is its own
   * writer, so two makes of the same picture never write, move or discard each other's file. It
   * ends in the picture's own extension, which the encoder reads the format from.
   */
  fun asideOf(
    part: TapePart,
    writer: String,
  ): String = prefix(part.id) + part.labelMoment.inWholeMilliseconds + '.' + writer + AsideSuffix + Extension

  /** A writer no other make has. */
  @OptIn(ExperimentalUuidApi::class)
  fun newWriter(): String = Uuid.random().toHexString()

  /** True for a picture that is still being written, or was left half written when the app stopped. */
  fun isAside(name: String): Boolean = name.endsWith(AsideSuffix + Extension)

  /** True for every picture of [part], whatever moment it was taken at. */
  fun isOf(
    name: String,
    part: PartId,
  ): Boolean = partOf(name) == part

  /** The part a stored picture belongs to, null for a file that is not one. */
  fun partOf(name: String): PartId? =
    name
      .takeIf { it.endsWith(Extension) && Separator in it }
      ?.substringBeforeLast(Separator)
      ?.let(::PartId)

  private fun prefix(part: PartId) = part.value + Separator
}
