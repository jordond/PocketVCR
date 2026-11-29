package com.pocketvcr.core.data.tape

import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoRef
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

class RoomTapeRepositoryIdentityTest {
  private val rig = RoomTapeRig()
  private val access = rig.access
  private val identity = rig.identity
  private val repository = rig.repository
  private val length = 2.minutes
  private val listed = VideoRef.Uri("content://media/external/video/media/42")
  private val picked = VideoRef.Uri("content://media/picker/0/com.android.providers.media.photopicker/media/42")

  init {
    identity.sameAs[picked] = listed
  }

  @AfterTest
  fun tearDown() = rig.close()

  @Test
  fun add_ofTheSameVideoThroughAnotherUri_returnsTheTapeAlreadyOnShelf() =
    runTest {
      val first = repository.addVideo(listed, length)

      val again = repository.addVideo(picked, length)

      assertEquals(first, again)
      assertEquals(listOf(first), repository.tapes.first())
    }

  @Test
  fun restore_ofTheSameVideoThroughAnotherUri_putsTheTapeBackBesideTheOther() =
    runTest {
      val onShelf = repository.addVideo(listed, length)

      repository.restore(tape(picked, id = "other", name = "Other"))

      assertEquals(setOf(onShelf.id, TapeId("other")), repository.tapes.first().mapTo(mutableSetOf()) { it.id })
    }

  @Test
  fun discard_ofTheSameVideoThroughAnotherUri_keepsTheVideo() =
    runTest {
      val removed = repository.addVideo(picked, length)
      repository.remove(removed.id)
      repository.addVideo(listed, length)

      repository.discard(removed)

      assertEquals(emptyList(), access.forgotten)
    }
}
