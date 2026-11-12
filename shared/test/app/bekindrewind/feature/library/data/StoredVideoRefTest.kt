package app.bekindrewind.feature.library.data

import app.bekindrewind.core.domain.tape.VideoRef
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class StoredVideoRefTest {
  @Test
  fun decode_uriStoredBeforeTheStampExisted_hasNoStamp() {
    val old = """{"type":"app.bekindrewind.core.domain.tape.VideoRef.Uri","uri":"content://media/video/7"}"""

    assertEquals(
      VideoRef.Uri("content://media/video/7"),
      Json.decodeFromString(VideoRef.serializer(), old),
    )
  }

  @Test
  fun toJson_uriWithStamp_roundTrips() {
    val stamped = VideoRef.Uri("content://media/external/video/media/7", stamp = "5:9")

    assertEquals(stamped, Json.decodeFromString(VideoRef.serializer(), stamped.toJson()))
  }
}
