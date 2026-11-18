package com.pocketvcr.feature.library.domain

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.domain.membership.FakeMembershipRepository
import com.pocketvcr.core.domain.membership.GuestLimits
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.tape.AddPartsOutcome
import com.pocketvcr.core.domain.tape.FakeTapeRepository
import com.pocketvcr.core.domain.tape.NewPart
import com.pocketvcr.core.domain.tape.Tape
import com.pocketvcr.core.domain.tape.TapeId
import com.pocketvcr.core.domain.tape.TapeLimits
import com.pocketvcr.core.domain.tape.TapePart
import com.pocketvcr.core.domain.tape.TapeRepository
import com.pocketvcr.core.domain.tape.VideoInfo
import com.pocketvcr.core.domain.tape.VideoRef
import com.pocketvcr.core.domain.tape.addVideo
import com.pocketvcr.core.platform.files.FakeVideoDownloads
import com.pocketvcr.core.platform.files.FakeVideoIdentity
import com.pocketvcr.core.platform.media.FakeRecordedDateReader
import com.pocketvcr.core.platform.media.FakeVideoProber
import com.pocketvcr.core.platform.media.MediaError
import com.pocketvcr.core.platform.media.ProbeOutcome
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.minutes

class DefaultAddPartsTest {
  private val length = 3.minutes
  private val repository = FakeTapeRepository()
  private val info = VideoInfo(duration = length, displaySize = IntSize(1920, 1080), frameRate = 30f)
  private val prober = FakeVideoProber(ProbeOutcome.Playable(info))
  private val identity = FakeVideoIdentity()
  private val membership = FakeMembershipRepository()
  private val addParts =
    DefaultAddParts(
      repository,
      NewPartReader(prober, FakeRecordedDateReader(), FakeVideoDownloads()),
      identity,
      membership,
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
  fun addParts_aPickThatGoesOverTheTape_addsWhatFitsAndNamesTheRest() =
    runTest {
      membership.standing.value = Standing(hasCard = true)
      val tape = repository.addVideo(video("0"), length)
      val pick = (1..TapeLimits.MostVideos + 2).map { video("$it") }

      val outcome = addParts(tape, pick)

      val full = assertIs<AddPartsOutcome.TapeFull>(outcome)
      assertEquals(TapeLimits.MostVideos, videosOn(tape).size)
      assertEquals(pick.take(TapeLimits.MostVideos - 1), full.added.map { it.video })
      assertEquals(pick.drop(TapeLimits.MostVideos - 1), full.left)
    }

  @Test
  fun addParts_aGuestsPickThatGoesOverTheShelf_addsWhatFitsAndNamesTheRest() =
    runTest {
      val tape = repository.addVideo(video("0"), length)
      val pick = (1..GuestLimits.ShelfVideos).map { video("$it") }

      val outcome = addParts(tape, pick)

      val full = assertIs<AddPartsOutcome.ShelfFull>(outcome)
      assertEquals(pick.take(GuestLimits.ShelfVideos - 1), full.added.map { it.video })
      assertEquals(listOf(pick.last()), full.left)
    }

  @Test
  fun addParts_aGuestsShelf_countsAVideoOnTwoTapesTwice() =
    runTest {
      val shared = video("shared")
      repository.addVideo(shared, length)
      val tape = repository.addVideo(video("a"), length)
      addParts(tape, listOf(shared))
      repeat(GuestLimits.ShelfVideos - 3) { repository.addVideo(video("t$it"), length) }

      val outcome = addParts(tape, listOf(video("x")))

      assertIs<AddPartsOutcome.ShelfFull>(outcome)
    }

  @Test
  fun addParts_aGuestsShelfCountsEveryPartOfEveryTape_whenAddingToAnotherTape() =
    runTest {
      val several = tapeOf("a", "b", "c", "d")
      val other = repository.addVideo(video("z"), length)
      val outcome = addParts(other, listOf(video("y"), video("x")))

      val full = assertIs<AddPartsOutcome.ShelfFull>(outcome)
      assertEquals(listOf(video("y")), full.added.map { it.video })
      assertEquals(listOf(video("x")), full.left)
      assertEquals(
        4,
        repository.current
          .single { it.id == several.id }
          .parts.size,
      )
    }

  @Test
  fun addParts_aMembersShelf_isNotLimited() =
    runTest {
      membership.standing.value = Standing(hasCard = true)
      val tape = repository.addVideo(video("0"), length)

      val outcome = addParts(tape, (1..GuestLimits.ShelfVideos + 3).map { video("$it") })

      assertIs<AddPartsOutcome.Added>(outcome)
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
  fun addParts_whenTheTapeFilledWhileTheVideosWereRead_namesTheVideosThatDidNotFit() =
    runTest {
      val tape = repository.addVideo(video("0"), length)
      val refusing =
        object : TapeRepository by repository {
          override suspend fun addParts(
            tape: TapeId,
            videos: List<NewPart>,
          ): List<TapePart> = emptyList()
        }
      val sut =
        DefaultAddParts(
          refusing,
          NewPartReader(prober, FakeRecordedDateReader(), FakeVideoDownloads()),
          identity,
          membership,
        )

      val outcome = sut(tape, listOf(video("a")))

      val full = assertIs<AddPartsOutcome.TapeFull>(outcome)
      assertEquals(listOf(video("a")), full.left)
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
          membership,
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
          membership,
        )

      assertEquals(AddPartsOutcome.TapeGone, sut(tape, listOf(video("a"))))
    }

  @Test
  fun addParts_aPickStoppedByTheShelfAndByTheTape_keepsTheReasonsApart() =
    runTest {
      val tape = repository.addVideo(video("0"), length)
      repository.addParts(tape.id, (1 until GuestLimits.ShelfVideos - 1).map { NewPart(video("t$it"), length, null) })
      val refusing =
        object : TapeRepository by repository {
          override suspend fun addParts(
            tape: TapeId,
            videos: List<NewPart>,
          ): List<TapePart> = emptyList()
        }
      val sut =
        DefaultAddParts(
          refusing,
          NewPartReader(prober, FakeRecordedDateReader(), FakeVideoDownloads()),
          identity,
          membership,
        )

      val outcome = sut(tape, listOf(video("a"), video("b"), video("c")))

      val full = assertIs<AddPartsOutcome.ShelfFull>(outcome)
      assertEquals(listOf(video("b"), video("c")), full.left)
      assertEquals(listOf(video("a")), full.tapeFull)
    }
}
