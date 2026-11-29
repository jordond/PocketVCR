package com.pocketvcr.core.domain.membership

import com.pocketvcr.core.model.membership.Gate
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class GateRequestsTest {
  @Test
  fun request_beforeTheHostCollects_reachesItOnceItDoes() =
    runTest {
      val gates = GateRequests()

      gates.request(Gate.Quality)
      gates.request(Gate.Watermark)

      assertEquals(listOf(Gate.Quality, Gate.Watermark), gates.requests.take(2).toList())
    }

  @Test
  fun request_reachesOneCollectorOnce() =
    runTest {
      val gates = GateRequests()
      val first = mutableListOf<Gate>()
      val second = mutableListOf<Gate>()
      val one = launch { gates.requests.collect { first += it } }
      val other = launch { gates.requests.collect { second += it } }
      runCurrent()

      gates.request(Gate.Shelf)
      runCurrent()

      assertEquals(listOf(Gate.Shelf), first + second)
      one.cancel()
      other.cancel()
    }
}
