package com.pocketvcr.core.platform.analytics

import com.pocketvcr.core.model.app.ServerAddress
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.request.HttpRequestData
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

private val Ours = headersOf(EventsHeader, EventsStored)

private val Server = checkNotNull(ServerAddress.parse("https://api.example.com"))

class HttpEventSenderTest {
  private val requests = mutableListOf<HttpRequestData>()

  private fun sender(handler: MockRequestHandler) =
    HttpEventSender({ Server }, engine = {
      MockEngine { request ->
        requests += request
        handler(request)
      }
    })

  private suspend fun answer(
    status: HttpStatusCode,
    headers: Headers = Ours,
    body: String = "",
  ): SendOutcome = sender { respond(body, status, headers) }.send("{}")

  @Test
  fun send_postsTheBodyAsJson_withAPlainUserAgentAndNothingElse() =
    runTest {
      sender { respond("", HttpStatusCode.NoContent, Ours) }.send("""{"install":"x"}""")

      val request = requests.single()
      assertEquals(HttpMethod.Post, request.method)
      assertEquals("${Server.value}/v1/events", request.url.toString())
      assertEquals("""{"install":"x"}""", request.body.toByteArray().decodeToString())
      assertEquals("application/json", request.body.contentType.toString())
      assertEquals("PocketVCR", request.headers[HttpHeaders.UserAgent])
      assertEquals(null, request.headers[HttpHeaders.Cookie])
    }

  @Test
  fun a204WithTheHeader_isStored() =
    runTest {
      assertEquals(SendOutcome.Stored, answer(HttpStatusCode.NoContent))
    }

  @Test
  fun a400OrA413WithTheHeader_isRefused() =
    runTest {
      assertEquals(SendOutcome.Refused, answer(HttpStatusCode.BadRequest))
      assertEquals(SendOutcome.Refused, answer(HttpStatusCode.PayloadTooLarge))
    }

  @Test
  fun a410WithTheHeader_isRetired() =
    runTest {
      assertEquals(SendOutcome.Retired, answer(HttpStatusCode.Gone))
    }

  @Test
  fun a429WithTheHeader_waitsForRetryAfter() =
    runTest {
      val headers =
        Headers.build {
          append(EventsHeader, EventsStored)
          append(HttpHeaders.RetryAfter, "45")
        }

      assertEquals(SendOutcome.Wait(45), answer(HttpStatusCode.TooManyRequests, headers))
      assertEquals(SendOutcome.Wait(60), answer(HttpStatusCode.TooManyRequests))
    }

  @Test
  fun a5xxWithTheHeader_isAFailure() =
    runTest {
      assertIs<SendOutcome.Failed>(answer(HttpStatusCode.InternalServerError))
    }

  @Test
  fun anyStatusWithoutTheHeader_isAFailure_sinceItIsNotTheApis() =
    runTest {
      // A captive portal's login page, a proxy's refusal, a route that is not there.
      val statuses =
        listOf(
          HttpStatusCode.OK,
          HttpStatusCode.NoContent,
          HttpStatusCode.BadRequest,
          HttpStatusCode.Forbidden,
          HttpStatusCode.NotFound,
          HttpStatusCode.Gone,
          HttpStatusCode.PayloadTooLarge,
          HttpStatusCode.TooManyRequests,
          HttpStatusCode.BadGateway,
        )

      statuses.forEach { status ->
        assertIs<SendOutcome.Failed>(answer(status, Headers.Empty, body = "<html>Sign in</html>"), "$status")
      }
    }

  @Test
  fun theHeaderWithAnotherValue_isNotTheApis() =
    runTest {
      assertIs<SendOutcome.Failed>(answer(HttpStatusCode.NoContent, headersOf(EventsHeader, "yes")))
    }

  @Test
  fun noNetwork_isAFailure() =
    runTest {
      assertIs<SendOutcome.Failed>(sender { throw IOException("no route to host") }.send("{}"))
    }

  @Test
  fun send_cancelled_isCancelled_notAFailure() =
    runTest {
      val sender = sender { awaitCancellation() }
      var answered = false

      val job =
        launch {
          sender.send("{}")
          answered = true
        }
      runCurrent()
      job.cancelAndJoin()

      assertFalse(answered)
      assertTrue(job.isCancelled)
    }

  @Test
  fun erase_sendsADeleteWithTheId_andIsTrueOnlyForOur204() =
    runTest {
      assertTrue(sender { respond("", HttpStatusCode.NoContent, Ours) }.erase("the-id"))

      val request = requests.single()
      assertEquals(HttpMethod.Delete, request.method)
      assertEquals("""{"install":"the-id"}""", request.body.toByteArray().decodeToString())

      assertFalse(sender { respond("", HttpStatusCode.NoContent) }.erase("the-id"))
      assertFalse(sender { respond("", HttpStatusCode.InternalServerError, Ours) }.erase("the-id"))
      assertFalse(sender { throw IOException("no network") }.erase("the-id"))
    }

  @Test
  fun noServer_sendsNothing_andFails() =
    runTest {
      val sender =
        HttpEventSender({ null }, engine = {
          MockEngine { request ->
            requests += request
            respond("")
          }
        })

      assertIs<SendOutcome.Failed>(sender.send("{}"))
      assertFalse(sender.erase("install-1"))
      assertTrue(requests.isEmpty())
    }
}
