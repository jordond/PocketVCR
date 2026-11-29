package com.pocketvcr.core.data.tape

import com.pocketvcr.core.model.tape.add.TapeReuse
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.video.FakeVideoIdentity
import com.pocketvcr.core.platform.video.matchKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes

class SoleTapeTest {
  private val identity = FakeVideoIdentity()
  private val video = VideoRef.File("a.mp4")
  private val kept = VideoRef.Kept("copy")
  private val repository = FakeTapeRepository()

  @Test
  fun soleTapeOf_aVideoThatIsTheOnlyOneOnTwoTapes_isTheFirstOfTheShelf() =
    kotlinx.coroutines.test.runTest {
      repository.addVideo(video, 1.minutes)
      repository.addVideo(video, 1.minutes, reuse = TapeReuse.Never)
      val shelf = repository.current.sortedByDescending { it.addedAt }

      assertEquals(shelf.first(), identity.soleTapeOf(video, shelf))
      assertEquals(shelf.first(), identity.soleTapes(shelf)[identity.matchKey(video)])
    }

  @Test
  fun soleTapeAndSoleTapes_aKeptCopyIsOnNoOtherTape_inBoth() =
    kotlinx.coroutines.test.runTest {
      repository.addVideo(kept, 1.minutes)
      val shelf = repository.current

      assertNull(identity.soleTapeOf(kept, shelf))
      assertEquals(emptyMap(), identity.soleTapes(shelf))
    }
}
