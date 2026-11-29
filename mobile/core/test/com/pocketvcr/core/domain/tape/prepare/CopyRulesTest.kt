package com.pocketvcr.core.domain.tape.prepare

import androidx.compose.ui.unit.IntSize
import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.domain.tape.takeOff
import com.pocketvcr.core.model.tape.NewPart
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.prepare.CopyRule
import com.pocketvcr.core.model.tape.prepare.copyRule
import com.pocketvcr.core.model.tape.prepare.needsCopy
import com.pocketvcr.core.model.tape.prepare.preparing
import com.pocketvcr.core.model.tape.tape
import com.pocketvcr.core.model.tape.video.VideoInfo
import com.pocketvcr.core.model.tape.video.VideoRef
import com.pocketvcr.core.model.tape.wholeVideo
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

private fun part(id: String) = wholeVideo(PartId(id), VideoRef.File("$id.mp4"), 1.minutes)

private fun info(
  width: Int,
  height: Int,
) = VideoInfo(1.minutes, IntSize(width, height), frameRate = 30f)

class CopyRulesTest {
  private val a = part("a")
  private val b = part("b")
  private val c = part("c")

  @Test
  fun aTapeOfOneWholeVideo_underOneThousandAndEightyP_isNotCopied() {
    val rule = listOf(a).copyRule(a)

    assertEquals(CopyRule.WhenTooLarge, rule)
    assertFalse(rule.needsCopy(info(1920, 1080)))
  }

  @Test
  fun aTapeOfOneWholeVideo_overOneThousandAndEightyP_isCopied() {
    val rule = listOf(a).copyRule(a)

    assertTrue(rule.needsCopy(info(3840, 2160)))
    assertTrue(rule.needsCopy(info(2160, 3840)))
  }

  @Test
  fun aTrimmedVideo_isAlwaysCopied_evenAloneAndSmall() {
    val trimmed = a.copy(from = 5.seconds)

    assertEquals(CopyRule.Always, listOf(trimmed).copyRule(trimmed))
    assertTrue(CopyRule.Always.needsCopy(info(640, 480)))
  }

  @Test
  fun everyVideoOnATapeOfSeveral_isAlwaysCopied() {
    val parts = listOf(a, b, c)

    assertEquals(parts.map { CopyRule.Always }, parts.map { parts.copyRule(it) })
  }

  @Test
  fun aTapeOfOne_hasNothingThatIsAlwaysCopied() {
    assertEquals(CopyRule.WhenTooLarge, listOf(a).copyRule(a))
  }

  @Test
  fun addingASecondVideo_preparesTheFirstAsWell() {
    assertEquals(listOf(a, b), preparing(before = listOf(a), after = listOf(a, b)))
  }

  @Test
  fun addingAThird_preparesOnlyTheNewOne() {
    assertEquals(listOf(c), preparing(before = listOf(a, b), after = listOf(a, b, c)))
  }

  @Test
  fun addingSeveralToATapeOfOne_preparesAllOfThemInOrder() {
    assertEquals(listOf(a, b, c), preparing(before = listOf(a), after = listOf(a, b, c)))
  }

  @Test
  fun trimmingTheVideoOfATapeOfOne_preparesIt() {
    val trimmed = a.copy(to = 30.seconds)

    assertEquals(listOf(trimmed), preparing(before = listOf(a), after = listOf(trimmed)))
  }

  @Test
  fun trimmingAVideoOnATapeOfSeveral_preparesNothing() {
    val trimmed = b.copy(from = 5.seconds)

    assertEquals(emptyList(), preparing(before = listOf(a, b), after = listOf(a, trimmed)))
  }

  @Test
  fun aNewTapeOfOne_preparesItsVideo() {
    assertEquals(listOf(a), preparing(before = emptyList(), after = listOf(a)))
  }

  @Test
  fun takingAVideoOff_preparesNothing() {
    assertEquals(emptyList(), preparing(before = listOf(a, b), after = listOf(a)))
  }

  @Test
  fun takeOff_oneOfTheAdded_leavesTheOthersOnTheTape() =
    runTest {
      val repository = FakeTapeRepository()
      val tape = repository.addVideo(a.video, 1.minutes)
      val before = repository.current.single().parts
      val added = repository.addParts(tape.id, listOf(b, c).map { NewPart(it.video, 1.minutes, null) })

      val allGone = repository.takeOff(tape.id, listOf(added[1].id))

      assertTrue(allGone)
      val now = repository.current.single().parts
      assertEquals(listOf(before.single().id, added[0].id), now.map { it.id })
      assertTrue(now.first().ready)
    }

  @Test
  fun takeOff_everythingAdded_leavesTheFirstPartReady() =
    runTest {
      val repository = FakeTapeRepository()
      val tape = repository.addVideo(a.video, 1.minutes)
      val before = repository.current.single().parts
      val added = repository.addParts(tape.id, listOf(b, c).map { NewPart(it.video, 1.minutes, null) })

      repository.takeOff(tape.id, added.map { it.id })

      assertEquals(
        listOf(before.single().id),
        repository.current
          .single()
          .parts
          .map { it.id },
      )
      assertTrue(
        repository.current
          .single()
          .parts
          .single()
          .ready,
      )
    }

  @Test
  fun takeOff_theLastPartOnATape_isRefused() =
    runTest {
      val repository = FakeTapeRepository()
      val tape = repository.addVideo(a.video, 1.minutes)

      assertFalse(
        repository.takeOff(
          tape.id,
          listOf(
            repository.current
              .single()
              .parts
              .single()
              .id,
          ),
        ),
      )
      assertEquals(
        1,
        repository.current
          .single()
          .parts.size,
      )
    }
}
