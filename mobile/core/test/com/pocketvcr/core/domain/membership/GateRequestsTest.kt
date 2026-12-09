package com.pocketvcr.core.domain.membership

import com.pocketvcr.core.model.membership.Gate
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class GateRequestsTest {
  @Test
  fun request_beforeTheHostCollects_reachesItOnceItDoes() =
    runTest {
      val gates = GateRequests()

      gates.request(Gate.Quality)
      gates.request(Gate.Watermark)

      assertEquals(
        listOf(Gate.Quality, Gate.Watermark),
        gates.requests
          .take(2)
          .toList()
          .map { it.gate },
      )
    }

  @Test
  fun request_reachesOneCollectorOnce() =
    runTest {
      val gates = GateRequests()
      val first = mutableListOf<Gate>()
      val second = mutableListOf<Gate>()
      val one = launch { gates.requests.collect { first += it.gate } }
      val other = launch { gates.requests.collect { second += it.gate } }
      runCurrent()

      gates.request(Gate.Watermark)
      runCurrent()

      assertEquals(listOf(Gate.Watermark), first + second)
      one.cancel()
      other.cancel()
    }

  @Test
  fun ask_suspendsUntilTheRequestIsAnswered_andGivesTheAnswer() =
    runTest {
      val gates = GateRequests()
      val answer = async { gates.ask(Gate.MembersPack, GateAside.SaveInSleeve) }
      runCurrent()
      val request = gates.requests.first()

      assertEquals(GateAside.SaveInSleeve, request.aside)
      assertFalse(answer.isCompleted)

      request.answer(GateAnswer.Aside)
      request.answer(GateAnswer.Closed)

      assertEquals(GateAnswer.Aside, answer.await())
    }
}
