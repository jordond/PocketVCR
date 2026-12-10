@file:OptIn(ExperimentalFilmstripApi::class)

package com.pocketvcr.core.platform.media.filmstrip

import com.pocketvcr.core.model.export.OnScreenText
import com.pocketvcr.core.model.export.TapeLeader
import com.pocketvcr.core.model.look.PictureRatio
import com.pocketvcr.core.model.look.PictureShape
import com.pocketvcr.core.model.look.TapeFormat
import com.pocketvcr.core.model.look.VhsLook
import com.pocketvcr.core.model.tape.FrameGrid
import com.pocketvcr.core.model.tape.PartId
import com.pocketvcr.core.model.tape.TapePart
import com.pocketvcr.core.model.tape.runtime
import com.pocketvcr.core.model.tape.video.VideoRef
import dev.jordond.filmstrip.ExperimentalFilmstripApi
import dev.jordond.filmstrip.edit.Clip
import dev.jordond.filmstrip.edit.Composition
import dev.jordond.filmstrip.edit.TrackContent
import dev.jordond.filmstrip.effects.filters.camcorder.Camcorder
import dev.jordond.filmstrip.effects.filters.camcorder.OsdElement
import dev.jordond.filmstrip.effects.filters.camcorder.TransportMode
import dev.jordond.filmstrip.effects.filters.vhs.Vhs
import dev.jordond.filmstrip.effects.overlay.ImageOverlay
import dev.jordond.filmstrip.effects.overlay.OverlayPosition
import dev.jordond.filmstrip.geometry.Anchor
import dev.jordond.filmstrip.media.ImageSource
import dev.jordond.filmstrip.media.MediaSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val Recorded = Instant.parse("2020-05-05T10:00:00Z")
private val Added = Instant.parse("2024-01-01T08:00:00Z")
private val Play = Camcorder(listOf(OsdElement.Transport(TransportMode.Play)), aboveOverlays = true)
private val BarsPng = byteArrayOf(1, 2, 3)
private val ClunkWav = byteArrayOf(4, 5, 6)
private val Media = LeaderMedia(bars = BarsPng, clunk = ClunkWav)

class CompositionLeaderTest {
  private val factory = CompositionFactory()
  private val source = MediaSource.ofPath("/videos/a.mp4")

  private fun part(
    name: String,
    length: Duration = 6.seconds,
    recordedAt: Instant? = null,
  ) = TapePart(PartId(name), VideoRef.File("/videos/$name.mp4"), length, null, null, recordedAt, ready = true)

  private fun resolved(part: TapePart) = ResolvedPart(part, MediaSource.ofPath("/videos/${part.id.value}.mp4"))

  private fun Clip.stamp(): Camcorder = effects.filterIsInstance<Camcorder>().single()

  private fun assertLeader(
    clip: Clip,
    color: Int = TapeLeader.Blue,
  ) {
    val solid = assertIs<MediaSource.Solid>(clip.source)
    assertEquals(color, solid.color.argb)
    assertEquals(TapeLeader.Length - TapeLeader.SnowLength, solid.duration)
  }

  private fun tapeLeader(
    format: TapeFormat,
    text: OnScreenText = OnScreenText.DateStamp(Added),
  ): Clip {
    val look = VhsLook(shape = PictureShape.Square, format = format)
    val parts = listOf(resolved(part("a")), resolved(part("b")))
    return factory.create(parts, PictureRatio(16, 9), look, text, leader = Media).clips.first()
  }

  @Test
  fun create_tapeWithLeader_laysTheBlueFirstWithPlayAndNothingOfAPart() {
    val look = VhsLook(shape = PictureShape.Square)
    val parts = listOf(resolved(part("a")), resolved(part("b")))

    val composition = factory.create(parts, PictureRatio(16, 9), look, OnScreenText.DateStamp(Added), leader = Media)

    val leader = composition.clips.first()
    assertLeader(leader)
    assertEquals(listOf<Any>(Play), leader.effects)
    assertEquals(parts.map { it.part }.runtime() + TapeLeader.Length, composition.pictureLength())
  }

  @Test
  fun create_tapeWithLeader_laysEachFormatsLeaderWithItsLabel() {
    val bars = ImageOverlay(ImageSource.ofBytes(BarsPng), OverlayPosition.Centered(Anchor.Center), scale = 1f)
    val want =
      mapOf(
        TapeFormat.Vhs to Pair(TapeLeader.Blue, listOf<Any>(Play)),
        TapeFormat.Betamax to
          Pair(TapeLeader.Black, listOf<Any>(Camcorder(TapeFormat.Betamax.leaderText(), aboveOverlays = true))),
        TapeFormat.Hi8 to
          Pair(TapeLeader.Black, listOf<Any>(Camcorder(TapeFormat.Hi8.leaderText(), aboveOverlays = true))),
        TapeFormat.Cctv to
          Pair(TapeLeader.Black, listOf<Any>(Camcorder(TapeFormat.Cctv.leaderText(), aboveOverlays = true))),
        TapeFormat.Broadcast to
          Pair(TapeLeader.Black, listOf(bars, Camcorder(TapeFormat.Broadcast.leaderText(), aboveOverlays = true))),
      )

    TapeFormat.entries.forEach { format ->
      val (color, effects) = want.getValue(format)
      val leader = tapeLeader(format)
      assertLeader(leader, color)
      assertEquals(effects, leader.effects, "$format")
    }
  }

  @Test
  fun create_tapeWithLeaderAndPlayAndCounter_leavesTheLabelOffForEveryFormat() {
    TapeFormat.entries.forEach { format ->
      val labels = tapeLeader(format, OnScreenText.PlayAndCounter).effects.filterIsInstance<Camcorder>()
      assertTrue(labels.isEmpty(), "$format")
    }
  }

  private fun Composition.extraTracks() = tracks.drop(1)

  // The clunk's bytes have no length until filmstrip reads them, so the composition's own length is unknown here.
  private fun Composition.pictureLength() = tracks.first().duration

  @Test
  fun create_tapeWithLeader_opensOnTheClunkForADecksFormatsOnly() {
    val clunked = setOf(TapeFormat.Vhs, TapeFormat.Betamax)

    TapeFormat.entries.forEach { format ->
      val look = VhsLook(format = format)
      val tape = factory.create(listOf(resolved(part("a"))), PictureRatio(16, 9), look, leader = Media)
      val one = factory.create(source, look, part = part("a"), leader = Media)
      for (composition in listOf(tape, one)) {
        val tracks = composition.extraTracks()
        if (format in clunked) {
          val track = tracks.single()
          assertEquals(TrackContent.Audio, track.content, "$format")
          assertEquals(Duration.ZERO, track.start, "$format")
          assertEquals(listOf<MediaSource>(MediaSource.ofBytes(ClunkWav)), track.clips.map { it.source }, "$format")
        } else {
          assertTrue(tracks.isEmpty(), "$format")
        }
      }
    }
  }

  @Test
  fun create_withoutLeaderOrForThePlayer_hasNoClunk() {
    TapeFormat.entries.forEach { format ->
      val look = VhsLook(format = format)
      assertTrue(factory.create(listOf(resolved(part("a"))), PictureRatio(16, 9), look).extraTracks().isEmpty())
      assertTrue(factory.create(source, look, part = part("a")).extraTracks().isEmpty())
    }
  }

  @Test
  fun create_vhsLeaderWithoutItsClunk_isRefused() {
    assertFailsWith<IllegalArgumentException> {
      factory.create(listOf(resolved(part("a"))), null, VhsLook(), leader = LeaderMedia())
    }
  }

  @Test
  fun create_broadcastLeaderWithoutItsBars_isRefused() {
    val look = VhsLook(format = TapeFormat.Broadcast)

    assertFailsWith<IllegalArgumentException> {
      factory.create(listOf(resolved(part("a"))), null, look, leader = LeaderMedia())
    }
  }

  @Test
  fun create_tapeForThePlayer_hasNoLeaderInAnyFormat() {
    TapeFormat.entries.forEach { format ->
      val composition = factory.create(listOf(resolved(part("a"))), PictureRatio(16, 9), VhsLook(format = format))
      assertTrue(composition.clips.none { it.source is MediaSource.Solid }, "$format")
    }
  }

  @Test
  fun create_tapeWithLeader_endsOnSnowWithNoLabelInEveryFormat() {
    TapeFormat.entries.forEach { format ->
      val look = VhsLook(format = format, seed = 11)
      val composition = factory.create(listOf(resolved(part("a"))), null, look, leader = Media)

      val (picture, snow) = composition.clips.take(2)
      val pictureSolid = assertIs<MediaSource.Solid>(picture.source)
      val snowSolid = assertIs<MediaSource.Solid>(snow.source)
      assertEquals(TapeLeader.Length, pictureSolid.duration + snowSolid.duration, "$format")
      assertEquals(TapeLeader.SnowLength, snowSolid.duration, "$format")
      assertEquals(pictureSolid.color, snowSolid.color, "$format")
      val vhs = assertIs<Vhs>(snow.effects.single(), "$format")
      assertEquals(1f, vhs.snow, "$format")
      assertEquals(0f, vhs.intensity, "$format")
      assertEquals(1f, vhs.settle?.from, "$format")
      assertEquals(TapeLeader.SnowLength, vhs.settle?.over, "$format")
      assertEquals(look.seed, vhs.seed, "$format")
    }
  }

  @Test
  fun create_tapeWithLeader_startsTheFirstVideoAtTheLeadersLength() {
    val composition = factory.create(listOf(resolved(part("a"))), null, VhsLook(), leader = Media)

    val before = composition.clips.take(2).sumOf { assertIs<MediaSource.Solid>(it.source).duration.inWholeMilliseconds }
    assertEquals(TapeLeader.Length.inWholeMilliseconds, before)
    assertEquals(Join.Dip, composition.clips[2].fadeIn)
  }

  @Test
  fun create_tapeWithLeaderAndPlayAndCounter_drawsPlayOnlyOnce() {
    val composition =
      factory.create(
        listOf(resolved(part("a"))),
        PictureRatio(16, 9),
        VhsLook(),
        OnScreenText.PlayAndCounter,
        leader = Media,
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
    val composition = factory.create(listOf(resolved(part("a"))), null, VhsLook(), leader = Media)

    assertEquals(4, composition.clips.size)
    val head = composition.clips[2]
    val rest = composition.clips[3]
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
        leader = Media,
      )

    // The stamp runs on the composition's clock, which reads the leader's two seconds when the video begins.
    val expected = VhsLook().dateStamp(Recorded - TapeLeader.Length).recordedAt
    assertEquals(expected, composition.clips[2].stamp().recordedAt)
    assertEquals(expected, composition.clips[3].stamp().recordedAt)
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

    val composition = factory.create(source, VhsLook(), OnScreenText.DateStamp(Added), part = video, leader = Media)

    assertEquals(4, composition.clips.size)
    assertLeader(composition.clips[0])
    val head = composition.clips[2]
    val rest = composition.clips[3]
    assertEquals(source, head.source)
    assertEquals(source, rest.source)
    assertEquals(Duration.ZERO, head.trim?.start)
    assertEquals(Join.Dip, head.fadeIn)
    assertEquals(head.trim?.endExclusive, rest.trim?.start)
    assertEquals(FrameGrid.floor(video.sourceLength), rest.trim?.endExclusive)
    val expected = VhsLook().dateStamp(Recorded - TapeLeader.Length).recordedAt
    assertEquals(expected, head.stamp().recordedAt)
    assertEquals(expected, rest.stamp().recordedAt)
    assertEquals(video.length + TapeLeader.Length, composition.pictureLength())
  }

  @Test
  fun create_oneVideoWithoutLeader_isOneUntrimmedClipAsItWas() {
    val video = part("a", recordedAt = Recorded)
    val look = VhsLook(shape = PictureShape.Square)

    val without = factory.create(source, look, OnScreenText.DateStamp(Added), part = video)
    val off = factory.create(source, look, OnScreenText.DateStamp(Added), part = video, leader = null)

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

    val with = factory.create(source, look, part = video, leader = Media)
    val without = factory.create(source, look, part = video)

    assertEquals(without.effects, with.effects)
    assertEquals(without.audioEffects, with.audioEffects)
    assertEquals(without.clips.single().effects, with.clips[3].effects)
  }
}
