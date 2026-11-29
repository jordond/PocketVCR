package com.pocketvcr.core.data.config

import com.pocketvcr.core.data.membership.FakeMembershipRepository
import com.pocketvcr.core.model.app.AppBuild
import com.pocketvcr.core.model.app.AppPlatform
import com.pocketvcr.core.model.app.AppVersion
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.store.AppUserId
import com.pocketvcr.core.platform.app.AppLocale
import com.pocketvcr.core.platform.app.FakeAppInfo
import com.pocketvcr.core.platform.storage.MemoryPersistedFactory
import com.pocketvcr.core.platform.storage.RecordedBackup
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

private val RevenueCatId = AppUserId("\$RCAnonymousID:0123456789abcdef")

private class FixedLocale(
  override val languageTag: String,
) : AppLocale

class DefaultConfigContextSourceTest {
  private val persisted = MemoryPersistedFactory()
  private val backup = RecordedBackup()
  private val membership = FakeMembershipRepository(appUserId = RevenueCatId)

  private fun source(membership: FakeMembershipRepository = this.membership) =
    DefaultConfigContextSource(
      FakeAppInfo(version = AppVersion("1.2.0"), platform = AppPlatform.Ios, build = AppBuild.parse("42")),
      membership,
      FixedLocale("fr-CA"),
      persisted,
      backup,
    )

  @OptIn(ExperimentalUuidApi::class)
  @Test
  fun installId_withAStoreId_isTheAppsOwnUuid() =
    runTest {
      val id = source().current().installId.value

      assertNotEquals(RevenueCatId.value, id)
      assertEquals(id, Uuid.parse(id).toString())
    }

  @Test
  fun installId_acrossCallsAndSources_isTheSame() =
    runTest {
      val first = source().current().installId

      assertEquals(first, source().current().installId)
      assertEquals(first, source(FakeMembershipRepository()).current().installId)
    }

  @Test
  fun current_readsTheAppAndTheLocale() =
    runTest {
      val context = source().current()

      assertEquals(AppPlatform.Ios, context.platform)
      assertEquals(AppVersion("1.2.0"), context.appVersion)
      assertEquals(AppBuild.parse("42"), context.build)
      assertEquals("fr-CA", context.locale)
    }

  @Test
  fun member_beforeTheStandingInHandIsRead_isTheStoredOne() =
    runTest {
      membership.stored = Standing(hasCard = true)

      assertTrue(source().current().member)
    }

  @Test
  fun installId_isLeftOutOfBackups() =
    runTest {
      source().current()

      assertEquals(listOf("install_id"), backup.excluded)
    }
}
