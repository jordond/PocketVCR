package com.pocketvcr.core.data.tape.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/**
 * Stores [frame] as a [com.pocketvcr.core.model.look.PictureRatio] in `width:height`, [look] as a
 * [com.pocketvcr.core.model.look.VhsLook] in JSON (null until the tape is first loaded), [sleeve],
 * [sleeveStyle] and [tapeCase] as enum names (a null case is a tape made before the case was a choice), and
 * [stickers] as [com.pocketvcr.core.model.tape.sleeve.LabelSticker] names joined by commas. [addedAt],
 * [lastPlayedAt] and [recordedAt] are milliseconds since the epoch.
 *
 * [labelPart] and [labelFromMs] hold the label picture's part and that part's in point at the time, in
 * milliseconds. Both are null until the picture is made. [labelTurns] and [labelMirrored] hold how that
 * part was turned at the time, as [TapePartEntity] stores a turn. [frameProvisional] says [frame] stands in for a first video
 * whose shape was not known when the tape was made.
 */
@Entity(tableName = "tape")
internal data class TapeEntity(
  @PrimaryKey val id: String,
  val name: String?,
  val frame: String,
  val addedAt: Long,
  val look: String? = null,
  val lastPlayedAt: Long? = null,
  val sleeve: String? = null,
  val recordedAt: Long? = null,
  val sleeveStyle: String? = null,
  val stickers: String? = null,
  val labelPart: String? = null,
  val labelFromMs: Long? = null,
  val frameProvisional: Boolean = false,
  @ColumnInfo(defaultValue = "0") val labelTurns: Int = 0,
  @ColumnInfo(defaultValue = "0") val labelMirrored: Boolean = false,
  val tapeCase: String? = null,
)
