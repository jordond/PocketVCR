package com.pocketvcr.core.domain.tape.add

import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.data.settings.FakeSettingsRepository
import com.pocketvcr.core.data.tape.FakeTapeRepository
import com.pocketvcr.core.data.tape.addVideo
import com.pocketvcr.core.domain.tape.prepare.FakePrepareParts
import com.pocketvcr.core.model.tape.add.NewLabel
import com.pocketvcr.core.model.tape.sleeve.Sleeve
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
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes

class DefaultAddPickedTest {
  private val length = 3.minutes
  private val repository = FakeTapeRepository()
  private val prober = FakeVideoProber(ProbeOutcome.Playable(videoInfo(length)))
  private val identity = FakeVideoIdentity()
  private val membership = FakeMembershipRepository()
  private val reader = NewPartReader(prober, FakeRecordedDateReader(), FakeVideoDownloads())
  private val addPicked =
    DefaultAddPicked(
      DefaultAddTape(repository, reader, identity, membership, FakeSettingsRepository()),
      DefaultAddParts(repository, reader, identity, membership),
      FakePrepareParts(),
      repository,
    )

  private fun video(name: String) = VideoRef.File("$name.mp4")

  @Test
  fun addPicked_withALabel_namesTheNewTapeAndGivesItTheSleeve() =
    runTest {
      val label = NewLabel("Summer", Sleeve.InkSoft)

      val started = assertIs<AddPickedOutcome.Started>(addPicked(listOf(video("a"), video("b")), null, label))

      val tape = repository.current.single { it.id == started.tape }
      assertEquals("Summer", tape.name)
      assertEquals(Sleeve.InkSoft, tape.sleeve)
      assertEquals(listOf(video("a"), video("b")), tape.parts.map { it.video })
    }

  @Test
  fun addPicked_ontoATape_keepsItsNameAndSleeve() =
    runTest {
      val onto = repository.addVideo(video("a"), length)

      addPicked(listOf(video("b")), onto, NewLabel("Summer", Sleeve.InkSoft))

      val tape = repository.current.single { it.id == onto.id }
      assertNull(tape.name)
      assertEquals(onto.sleeve, tape.sleeve)
      assertEquals(2, tape.parts.size)
    }
}
