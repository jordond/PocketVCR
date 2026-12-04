@file:OptIn(ExperimentalFilmstripApi::class)

package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.export.TapeLeader
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.FrameGrid
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.runtime
import com.pocketvcr.core.model.tape.video.VideoRef
import dev.jordond.filmstrip.ExperimentalFilmstripApi
import dev.jordond.filmstrip.edit.Clip
import dev.jordond.filmstrip.effects.filters.camcorder.Camcorder
import dev.jordond.filmstrip.effects.filters.camcorder.OsdElement
import dev.jordond.filmstrip.effects.filters.camcorder.TransportMode
import dev.jordond.filmstrip.effects.filters.vhs.Vhs
import dev.jordond.filmstrip.media.MediaSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val Recorded = Instant.parse("2020-05-05T10:00:00Z")
private val Added = Instant.parse("2024-01-01T08:00:00Z")
private val Play = Camcorder(listOf(OsdElement.Transport(TransportMode.Play)))

class CompositionLeaderTest {
  private val factory = CompositionFactory()
  private val source = MediaSource.of("/videos/a.mp4")

  private fun part(
    name: String,
    length: Duration = 6.seconds,
    recordedAt: Instant? = null,
  ) = TapePart(PartId(name), VideoRef.File("/videos/$name.mp4"), length, null, null, recordedAt, ready = true)

  private fun resolved(part: TapePart) = ResolvedPart(part, MediaSource.of("/videos/${part.id.value}.mp4"))

  private fun Clip.stamp(): Camcorder = effects.filterIsInstance<Camcorder>().single()

  private fun assertLeader(clip: Clip) {
    val solid = assertIs<MediaSource.Solid>(clip.source)
    assertEquals(TapeLeader.Color, solid.color)
    assertEquals(TapeLeader.Length, solid.duration)
  }

  @Test
  fun create_tapeWithLeader_laysTheBlueFirstWithPlayAndNothingOfAPart() {
    val look = VhsLook(shape = PictureShape.Square)
    val parts = listOf(resolved(part("a")), resolved(part("b")))

    val composition = factory.create(parts, PictureRatio(16, 9), look, OnScreenText.DateStamp(Added), leader = true)

    val leader = composition.clips.first()
    assertLeader(leader)
    assertEquals(listOf<Any>(Play), leader.effects)
    assertEquals(parts.map { it.part }.runtime() + TapeLeader.Length, composition.duration)
  }

  @Test
  fun create_tapeWithLeaderAndPlayAndCounter_drawsPlayOnlyOnce() {
    val composition =
      factory.create(
        listOf(resolved(part("a"))),
        PictureRatio(16, 9),
        VhsLook(),
        OnScreenText.PlayAndCounter,
        leader = true,
      )

    assertTrue(
      composition.clips
        .first()
        .effects
        .isEmpty(),
    )
  }

  @Test
  fun create_tapeWithLeader_rollsTheFirstVideoInAsALaterPart() {
    val composition = factory.create(listOf(resolved(part("a"))), null, VhsLook(), leader = true)

    assertEquals(3, composition.clips.size)
    val head = composition.clips[1]
    val rest = composition.clips[2]
    assertEquals(Join.Dip, head.fadeIn)
    assertEquals(FrameGrid.frames(Join.HeadFrames.toLong()), head.trim?.endExclusive)
    assertTrue(head.effects.any { it is Vhs })
    assertEquals(head.trim?.endExclusive, rest.trim?.start)
  }

  @Test
  fun create_tapeWithLeader_stampsTheFirstVideoAtItsOwnTime() {
    val composition =
      factory.create(
        listOf(resolved(part("a", recordedAt = Recorded))),
        null,
        VhsLook(),
        OnScreenText.DateStamp(Added),
        leader = true,
      )

    // The stamp runs on the composition's clock, which reads the leader's two seconds when the video begins.
    val expected = VhsLook().dateStamp(Recorded - TapeLeader.Length).recordedAt
    assertEquals(expected, composition.clips[1].stamp().recordedAt)
    assertEquals(expected, composition.clips[2].stamp().recordedAt)
  }

  @Test
  fun create_tapeWithoutLeader_isAsItWas() {
    val parts = listOf(resolved(part("a")), resolved(part("b")))

    val composition = factory.create(parts, PictureRatio(16, 9), VhsLook())

    assertTrue(composition.clips.none { it.source is MediaSource.Solid })
    assertEquals(parts.map { it.part }.runtime(), composition.duration)
  }

  @Test
  fun create_oneVideoWithLeader_laysTheBlueThenAHeadAndTheRest() {
    val video = part("a", recordedAt = Recorded)

    val composition = factory.create(source, VhsLook(), OnScreenText.DateStamp(Added), part = video, leader = true)

    assertEquals(3, composition.clips.size)
    assertLeader(composition.clips[0])
    val head = composition.clips[1]
    val rest = composition.clips[2]
    assertEquals(source, head.source)
    assertEquals(source, rest.source)
    assertEquals(Duration.ZERO, head.trim?.start)
    assertEquals(Join.Dip, head.fadeIn)
    assertEquals(head.trim?.endExclusive, rest.trim?.start)
    assertEquals(FrameGrid.floor(video.sourceLength), rest.trim?.endExclusive)
    val expected = VhsLook().dateStamp(Recorded - TapeLeader.Length).recordedAt
    assertEquals(expected, head.stamp().recordedAt)
    assertEquals(expected, rest.stamp().recordedAt)
    assertEquals(video.length + TapeLeader.Length, composition.duration)
  }

  @Test
  fun create_oneVideoWithoutLeader_isOneUntrimmedClipAsItWas() {
    val video = part("a", recordedAt = Recorded)
    val look = VhsLook(shape = PictureShape.Square)

    val without = factory.create(source, look, OnScreenText.DateStamp(Added), part = video)
    val off = factory.create(source, look, OnScreenText.DateStamp(Added), part = video, leader = false)

    val clip = without.clips.single()
    assertEquals(source, clip.source)
    assertNull(clip.trim)
    assertEquals(Duration.ZERO, clip.fadeIn)
    assertEquals(VhsLook().dateStamp(Recorded).recordedAt, clip.stamp().recordedAt)
    assertEquals(without, off)
  }

  @Test
  fun create_oneVideoWithLeader_keepsTheLookOnTheWholeCopy() {
    val look = VhsLook(shape = PictureShape.Square)
    val video = part("a")

    val with = factory.create(source, look, part = video, leader = true)
    val without = factory.create(source, look, part = video)

    assertEquals(without.effects, with.effects)
    assertEquals(without.audioEffects, with.audioEffects)
    assertEquals(without.clips.single().effects, with.clips[2].effects)
  }
}
