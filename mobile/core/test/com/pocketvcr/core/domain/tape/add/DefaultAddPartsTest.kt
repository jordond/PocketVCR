package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.model.media.MediaError
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.Tape
import com.pocketvcr.core.model.tape.TapeId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.add.AddPartsOutcome
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.ProbeOutcome
import com.pocketvcr.core.platform.media.metadata.FakeRecordedDateReader
import com.pocketvcr.core.platform.video.FakeVideoDownloads
import com.pocketvcr.core.platform.video.FakeVideoIdentity
import com.pocketvcr.testing.videoInfo
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.minutes

class DefaultAddPartsTest {
  private val length = 3.minutes
  private val repository = FakeTapeRepository()
  private val info = videoInfo(length)
  private val prober = FakeVideoProber(ProbeOutcome.Playable(info))
  private val identity = FakeVideoIdentity()
  private val addParts =
    DefaultAddParts(
      repository,
      NewPartReader(prober, FakeRecordedDateReader(), FakeVideoDownloads()),
      identity,
    )

  private fun video(name: String) = VideoRef.File("$name.mp4")

  private suspend fun tapeOf(vararg names: String): Tape {
    val first = repository.addVideo(video(names.first()), length)
    return first.also { tape -> addParts(tape, names.drop(1).map(::video)) }
  }

  private fun videosOn(tape: Tape) =
    repository.current
      .single { it.id == tape.id }
      .parts
      .map { it.video }

  @Test
  fun addParts_severalVideos_areAddedInTheOrderPickedAfterThoseThere() =
    runTest {
      val tape = repository.addVideo(video("a"), length)

      val outcome = addParts(tape, listOf(video("c"), video("b")))

      assertIs<AddPartsOutcome.Added>(outcome)
      assertEquals(listOf(video("a"), video("c"), video("b")), videosOn(tape))
    }

  @Test
  fun addParts_newParts_areNotReady() =
    runTest {
      val tape = repository.addVideo(video("a"), length)

      val outcome = addParts(tape, listOf(video("b")))

      assertEquals(listOf(false), outcome.added.map { it.ready })
    }

  @Test
  fun addParts_aVideoTheTapeHoldsAlready_isLeftOut() =
    runTest {
      val tape = repository.addVideo(video("a"), length)

      val outcome = addParts(tape, listOf(video("a"), video("b"), video("b")))

      assertIs<AddPartsOutcome.Added>(outcome)
      assertEquals(listOf(video("a"), video("b")), videosOn(tape))
    }

  @Test
  fun addParts_theSameVideoThroughAnotherUri_isLeftOut() =
    runTest {
      val listed = VideoRef.Uri("content://media/external/video/media/7")
      val picked = VideoRef.Uri("content://media/picker/0/media/7")
      identity.sameAs[picked] = listed
      val tape = repository.addVideo(listed, length)

      addParts(tape, listOf(picked))

      assertEquals(listOf<VideoRef>(listed), videosOn(tape))
    }

  @Test
  fun addParts_aVideoThatIsOnAnotherTape_isAdded() =
    runTest {
      repository.addVideo(video("b"), length)
      val tape = repository.addVideo(video("a"), length)

      val outcome = addParts(tape, listOf(video("b")))

      assertIs<AddPartsOutcome.Added>(outcome)
      assertEquals(listOf(video("a"), video("b")), videosOn(tape))
    }

  @Test
  fun addParts_ontoATapeOfMany_addsEveryVideo() =
    runTest {
      val tape = repository.addVideo(video("0"), length)
      addParts(tape, (1..11).map { video("$it") })
      val pick = (12..20).map { video("$it") }

      val outcome = addParts(repository.current.single(), pick)

      assertEquals(pick, assertIs<AddPartsOutcome.Added>(outcome).added.map { it.video })
      assertEquals(21, videosOn(tape).size)
    }

  @Test
  fun addParts_aVideoThatCannotBeRead_isNamedAndTheRestAreAdded() =
    runTest {
      val tape = repository.addVideo(video("0"), length)
      prober.outcomes[video("bad")] = ProbeOutcome.Unplayable(MediaError.Unreadable)

      val outcome = addParts(tape, listOf(video("bad"), video("good")))

      val unreadable = assertIs<AddPartsOutcome.Unreadable>(outcome)
      assertEquals(listOf(video("bad")), unreadable.which)
      assertEquals(listOf(video("0"), video("good")), videosOn(tape))
    }

  @Test
  fun addParts_aTapeThatIsGone_isTapeGoneAndAddsNothing() =
    runTest {
      val tape = repository.addVideo(video("0"), length)
      repository.remove(tape.id)

      val outcome = addParts(tape, listOf(video("a")))

      assertEquals(AddPartsOutcome.TapeGone, outcome)
      assertEquals(emptyList(), repository.current)
    }

  @Test
  fun addParts_aVideoTheRepositorySkippedAsADuplicate_isNotLeftOut() =
    runTest {
      val tape = repository.addVideo(video("0"), length)
      val racing =
        object : TapeRepository by repository {
          override suspend fun addParts(
            tape: TapeId,
            videos: List<NewPart>,
          ): List<TapePart> {
            repository.addParts(tape, listOf(videos.first()))
            return repository.addParts(tape, videos)
          }
        }
      val sut =
        DefaultAddParts(
          racing,
          NewPartReader(prober, FakeRecordedDateReader(), FakeVideoDownloads()),
          identity,
        )

      val outcome = sut(tape, listOf(video("a")))

      assertEquals(emptyList(), outcome.added)
      assertIs<AddPartsOutcome.Added>(outcome)
    }

  @Test
  fun addParts_aTapeRemovedWhileTheVideosWereRead_isTapeGone() =
    runTest {
      val tape = repository.addVideo(video("0"), length)
      val removing =
        object : TapeRepository by repository {
          override suspend fun addParts(
            tape: TapeId,
            videos: List<NewPart>,
          ): List<TapePart> {
            repository.remove(tape)
            return emptyList()
          }
        }
      val sut =
        DefaultAddParts(
          removing,
          NewPartReader(prober, FakeRecordedDateReader(), FakeVideoDownloads()),
          identity,
        )

      assertEquals(AddPartsOutcome.TapeGone, sut(tape, listOf(video("a"))))
    }
}
