package com.pocketvcr.feature.library.data.db

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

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
  /** Where the part is in the tape, counting from 0. */
  val position: Int,
  /** A [com.pocketvcr.core.domain.tape.VideoRef] as JSON. */
  val video: String,
  val sourceLengthMillis: Long,
  /** The in point, null for the start of the video. */
  val fromMillis: Long? = null,
  /** The out point, null for the end of the video. */
  val toMillis: Long? = null,
  /** Milliseconds since the epoch, null when the recording day is not known. */
  val recordedAt: Long? = null,
  val ready: Boolean,
  /** The picture's size as shown, null when it was not known when the video was added. */
  val widthPx: Int? = null,
  val heightPx: Int? = null,
  /** Where a crop is cut from the video, from 0 to 1, and 0.5 for its middle. */
  @ColumnInfo(defaultValue = "0.5") val cropAt: Float = 0.5f,
)
