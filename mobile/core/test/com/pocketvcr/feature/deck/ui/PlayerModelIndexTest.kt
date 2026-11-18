package com.pocketvcr.feature.deck.ui

import com.pocketvcr.core.domain.deck.Transport
import com.pocketvcr.resources.Res
import com.pocketvcr.resources.osd_index
import com.pocketvcr.resources.osd_wind_forward
import com.pocketvcr.resources.osd_wind_reverse
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerModelIndexTest : PlayerModelTestBase() {
  @Test
  fun indexLabel_target_isTheVideoNumberCountingFromOne() {
    assertEquals(Res.string.osd_index to 4, indexLabel(3))
  }

  @Test
  fun state_duringAnIndexWind_carriesTheTarget() =
    test {
      val model = model()
      become(Transport.FastForward)

      deck.update { it.copy(indexTarget = 3) }
      runCurrent()
      assertEquals(3, model.state.value.indexTarget)

      deck.update { it.copy(indexTarget = null) }
      runCurrent()
      assertNull(model.state.value.indexTarget)
    }

  @Test
  fun indexWord_inAWind_isTheTargetNumberAndTheWindLabelStaysWhenItReverses() {
    assertEquals(Res.string.osd_index to 4, indexWord(Transport.FastForward, 3))
    assertEquals(Res.string.osd_wind_forward, Transport.FastForward.windLabel)

    assertEquals(Res.string.osd_index to 2, indexWord(Transport.Rewind, 1))
    assertEquals(Res.string.osd_wind_reverse, Transport.Rewind.windLabel)
  }

  @Test
  fun indexWord_outsideAWind_isNothing() {
    assertNull(indexWord(Transport.Playing, 3))
    assertNull(indexWord(Transport.FastForward, null))
  }
}
