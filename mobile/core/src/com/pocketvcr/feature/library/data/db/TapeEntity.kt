package com.pocketvcr.feature.library.data.db

import androidx.room3.Entity
import androidx.room3.PrimaryKey

@Entity(tableName = "tape")
internal data class TapeEntity(
  @PrimaryKey val id: String,
  val name: String?,
  /** A [com.pocketvcr.core.domain.tape.VideoRef] as JSON. */
  val video: String,
  val durationMillis: Long,
  /** Milliseconds since the epoch. */
  val addedAt: Long,
  /** A [com.pocketvcr.core.domain.look.VhsLook] as JSON, null until the tape is first loaded. */
  val look: String? = null,
  /** Milliseconds since the epoch, null when never played. */
  val lastPlayedAt: Long? = null,
  /** A [com.pocketvcr.core.domain.tape.Sleeve] name, null for a tape stored before sleeves. */
  val sleeve: String? = null,
  /** Milliseconds since the epoch, null when the recording day is not known. */
  val recordedAt: Long? = null,
  /** A [com.pocketvcr.core.domain.tape.SleeveStyle] name, null for a tape stored before sleeve packs. */
  val sleeveStyle: String? = null,
  /** [com.pocketvcr.core.domain.tape.LabelSticker] names joined by commas, null for none. */
  val stickers: String? = null,
)
