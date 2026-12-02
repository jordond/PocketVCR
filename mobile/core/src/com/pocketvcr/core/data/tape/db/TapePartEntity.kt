package com.pocketvcr.core.data.tape.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * Stores [video] as a [com.pocketvcr.core.model.tape.video.VideoRef] in JSON, [position] counting from
 * 0, and [recordedAt] in milliseconds since the epoch. A null [fromMillis] is the video's start, a null
 * [toMillis] its end, and a null size was not known when the video was added. [cropAt] runs from 0 to 1.
 * [turns] counts quarter turns clockwise, and [mirrored] is applied after them. [zoom] runs from 1, and
 * [cropAcross] from 0 to 1 as [cropAt] does.
 */
@Entity(
  tableName = "tape_part",
  foreignKeys =
    [
      ForeignKey(
        entity = TapeEntity::class,
        parentColumns = ["id"],
        childColumns = ["tapeId"],
        onDelete = ForeignKey.CASCADE,
      ),
    ],
  indices = [Index("tapeId")],
)
internal data class TapePartEntity(
  @PrimaryKey val id: String,
  val tapeId: String,
  val position: Int,
  val video: String,
  val sourceLengthMillis: Long,
  val fromMillis: Long? = null,
  val toMillis: Long? = null,
  val recordedAt: Long? = null,
  val ready: Boolean,
  val widthPx: Int? = null,
  val heightPx: Int? = null,
  @ColumnInfo(defaultValue = "0.5") val cropAt: Float = 0.5f,
  @ColumnInfo(defaultValue = "0") val turns: Int = 0,
  @ColumnInfo(defaultValue = "0") val mirrored: Boolean = false,
  @ColumnInfo(defaultValue = "1.0") val zoom: Float = 1f,
  @ColumnInfo(defaultValue = "0.5") val cropAcross: Float = 0.5f,
)
