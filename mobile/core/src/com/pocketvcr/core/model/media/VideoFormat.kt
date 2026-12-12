package com.pocketvcr.core.model.media

import androidx.compose.runtime.Immutable

/**
 * Holds how a video is encoded, for a report on one that will not play and for the line the dialog shows of it.
 * [videoCodec] is the codec's kind (`Hevc`), and [codecName] its full name in the file (`hvc1`).
 */
@Immutable
internal data class VideoFormat(
  val videoCodec: String,
  val codecName: String,
  val codedWidth: Int,
  val codedHeight: Int,
  val rotation: Int,
  val frameRate: Float?,
  val bitDepth: Int?,
  val colorSpace: String,
  val hdr: String?,
  val audioCodec: String?,
) {
  /**
   * Keys and values for the report's context. Holds no name, path or size of the file.
   */
  val context: Map<String, String>
    get() =
      buildMap {
        put("video_codec", videoCodec)
        put("codec_name", codecName)
        put("coded_size", "${codedWidth}x$codedHeight")
        put("rotation", rotation.toString())
        frameRate?.let { put("frame_rate", it.toString()) }
        bitDepth?.let { put("bit_depth", it.toString()) }
        put("color_space", colorSpace)
        put("hdr", hdr ?: "none")
        put("audio_codec", audioCodec ?: "none")
      }
}
