package com.pocketvcr.core.data.config

import com.pocketvcr.core.model.app.AppBuild
import com.pocketvcr.core.model.app.AppPlatform
import com.pocketvcr.core.model.app.AppVersion
import com.pocketvcr.core.model.app.ServerAddress
import com.pocketvcr.core.model.config.ConfigContext
import com.pocketvcr.core.model.config.InstallId
import com.pocketvcr.core.model.config.RemoteConfig
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

private const val Body = """{"schema":1,"store":{"placements":{},"promos":[],"featured":[]},"experiments":[]}"""
private val Tag = ConfigTag("\"869fd811\"")

private val Context =
  ConfigContext(
    installId = InstallId("install-1"),
    platform = AppPlatform.Ios,
    appVersion = AppVersion("1.2.0"),
    build = AppBuild.parse("42"),
    locale = "en-CA",
    member = true,
  )

class HttpRemoteConfigSourceTest {
  private var server = FakeApiServer()
  private val requests = mutableListOf<HttpRequestData>()

  private fun source(
    timeout: Duration = ConfigTimeout,
    dispatcher: CoroutineDispatcher? = null,
    handler: MockRequestHandler,
  ) = HttpRemoteConfigSource(server, timeout = timeout, engine = {
    MockEngine(
      MockEngineConfig().apply {
        dispatcher?.let { this.dispatcher = it }
        addHandler { request ->
          requests += request
          handler(request)
        }
      },
    )
  })

  @Test
  fun fetch_sendsTheFactsOneHeaderEach() =
    runTest {
      source { respond(Body) }.fetch(Context, tag = null)

      val request = requests.single()
      assertEquals("${BuiltInServer.value}/v1/config", request.url.toString())
      assertEquals("install-1", request.headers["X-PVCR-Install"])
      assertEquals("ios", request.headers["X-PVCR-Platform"])
      assertEquals("1.2.0", request.headers["X-PVCR-Version"])
      assertEquals("42", request.headers["X-PVCR-Build"])
      assertEquals("en-CA", request.headers["X-PVCR-Locale"])
      assertEquals("true", request.headers["X-PVCR-Member"])
      assertEquals("PocketVCR", request.headers[HttpHeaders.UserAgent])
    }

  @Test
  fun fetch_withNoTag_sendsNoIfNoneMatch() =
    runTest {
      source { respond(Body) }.fetch(Context, tag = null)

      assertNull(requests.single().headers[HttpHeaders.IfNoneMatch])
    }

  @Test
  fun fetch_withATag_sendsItAsIfNoneMatch() =
    runTest {
      source { respond(Body) }.fetch(Context, tag = Tag)

      assertEquals(Tag.value, requests.single().headers[HttpHeaders.IfNoneMatch])
    }

  @Test
  fun fetch_withNoBuildOrVersion_leavesTheirHeadersOut() =
    runTest {
      source { respond(Body) }.fetch(Context.copy(appVersion = null, build = null, member = false), tag = null)

      val headers = requests.single().headers
      assertNull(headers["X-PVCR-Build"])
      assertNull(headers["X-PVCR-Version"])
      assertEquals("false", headers["X-PVCR-Member"])
    }

  @Test
  fun fetch_aChosenServer_isAsked() =
    runTest {
      server.choose(ServerAddress.parse("https://worker.example.com"))

      source { respond(Body) }.fetch(Context, tag = null)

      assertEquals("https://worker.example.com/v1/config", requests.single().url.toString())
    }

  @Test
  fun fetch_200_isChangedWithTheTagAndTheBody() =
    runTest {
      val fetched =
        source {
          respond(
            Body,
            headers = headersOf(HttpHeaders.ETag, Tag.value),
          )
        }.fetch(Context, tag = null)

      assertEquals(FetchOutcome.Changed(RemoteConfig(), Tag, Body), fetched)
    }

  @Test
  fun fetch_304_isNotModified() =
    runTest {
      assertEquals(
        FetchOutcome.NotModified,
        source { respond("", HttpStatusCode.NotModified) }.fetch(Context, tag = Tag),
      )
    }

  @Test
  fun fetch_500_isFailed() =
    runTest {
      assertEquals(
        FetchOutcome.Failed,
        source { respond("oops", HttpStatusCode.InternalServerError) }.fetch(Context, tag = null),
      )
    }

  @Test
  fun fetch_aBodyThatIsNotAnObject_isFailed() =
    runTest {
      assertEquals(FetchOutcome.Failed, source { respond("[1, 2]") }.fetch(Context, tag = null))
      assertEquals(FetchOutcome.Failed, source { respond("not json") }.fetch(Context, tag = null))
    }

  @Test
  fun fetch_aTimeout_isFailed() =
    runTest {
      // The answer would come long after the timeout, so only the client's timeout can end the request.
      // The engine runs on the test's scheduler, so both waits are virtual time.
      val fetched =
        source(timeout = 50.milliseconds, dispatcher = StandardTestDispatcher(testScheduler)) {
          delay(1.minutes)
          respond(Body)
        }.fetch(Context, tag = null)

      assertEquals(FetchOutcome.Failed, fetched)
    }

  @Test
  fun fetch_anIOException_isFailed() =
    runTest {
      assertEquals(FetchOutcome.Failed, source { throw IOException("offline") }.fetch(Context, tag = null))
    }

  @Test
  fun fetch_cancelled_passesTheCancellationOn() =
    runTest {
      val asked = CompletableDeferred<Unit>()
      var fetched: FetchOutcome? = null
      val source =
        source {
          asked.complete(Unit)
          awaitCancellation()
        }

      val job = launch { fetched = source.fetch(Context, tag = null) }
      asked.await()
      job.cancelAndJoin()

      assertTrue(job.isCancelled)
      assertNull(fetched)
      assertFalse(requests.isEmpty())
    }

  @Test
  fun fetch_noServer_isNone_andSendsNothing() =
    runTest {
      server = FakeApiServer(available = false, builtIn = null)

      assertEquals(FetchOutcome.None, source { respond(Body) }.fetch(Context, tag = null))
      assertTrue(requests.isEmpty())
    }
}
