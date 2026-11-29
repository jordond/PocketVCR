package com.pocketvcr.core.platform.media.metadata

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

private const val SecondsFromQuickTimeToUnixEpoch = 2_082_844_800L

class RecordedDateReaderJvmTest {
  @Test
  fun movieCreationTime_movieHeaderWithATime_isThatInstant() {
    val expected = Instant.parse("2020-02-29T12:00:00Z")
    val file = movieFile(expected.epochSeconds + SecondsFromQuickTimeToUnixEpoch)

    assertEquals(expected, movieCreationTime(file))
  }

  @Test
  fun movieCreationTime_movieHeaderWithZero_isUnknown() {
    assertNull(movieCreationTime(movieFile(0)))
  }

  @Test
  fun movieCreationTime_movieHeaderIn1904_isUnknown() {
    assertNull(movieCreationTime(movieFile(3600)))
  }

  @Test
  fun movieCreationTime_notAMovie_isUnknown() {
    val file = File.createTempFile("plain", ".mp4").apply { writeText("not a movie at all") }

    assertNull(movieCreationTime(file))
  }

  private fun movieFile(creationSeconds: Long): File {
    val header =
      ByteArrayOutputStream()
        .also {
          DataOutputStream(it).apply {
            writeInt(0)
            writeInt(creationSeconds.toInt())
            writeInt(0)
            writeInt(1000)
            writeInt(0)
          }
        }.toByteArray()
    val bytes =
      ByteArrayOutputStream()
        .also {
          DataOutputStream(it).apply {
            writeInt(8 + 8 + header.size)
            writeBytes("moov")
            writeInt(8 + header.size)
            writeBytes("mvhd")
            write(header)
          }
        }.toByteArray()
    return File.createTempFile("movie", ".mp4").apply { writeBytes(bytes) }
  }
}
