package com.pocketvcr.app

import com.pocketvcr.core.data.analytics.AnalyticsRun
import com.pocketvcr.core.data.config.RemoteConfigRepository
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.data.membership.StandingOverride
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.domain.analytics.AppOpenedTracker
import com.pocketvcr.core.domain.review.ReviewPrompter
import com.pocketvcr.core.domain.tape.prepare.PrepareParts
import com.pocketvcr.core.domain.tape.shelf.ShelfUpkeep
import com.pocketvcr.core.model.membership.StandingPreset
import com.pocketvcr.core.platform.crash.CrashReporter
import com.pocketvcr.core.platform.launch.LaunchSwitches
import com.pocketvcr.core.platform.sound.SoundEffects
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/**
 * Starts the app-scoped services once, from [App]'s first composition. Each service is lazy and first read
 * where [start] uses it, because building some of them starts their work: the order they are built in is the
 * order they start in.
 */
@Inject
internal class AppStartup(
  private val crashReporter: Lazy<CrashReporter>,
  private val membership: Lazy<MembershipRepository>,
  private val analyticsRun: Lazy<AnalyticsRun>,
  private val reviewPrompter: Lazy<ReviewPrompter>,
  private val standingOverride: Lazy<StandingOverride>,
  private val remoteConfig: Lazy<RemoteConfigRepository>,
  private val appOpened: Lazy<AppOpenedTracker>,
  private val prepareParts: Lazy<PrepareParts>,
  private val shelfUpkeep: Lazy<ShelfUpkeep>,
  private val soundEffects: Lazy<SoundEffects>,
  private val settings: Lazy<SettingsRepository>,
  private val clock: Clock,
  private val timeZone: TimeZone,
) {
  /**
   * Returns only when cancelled: the deck's sounds follow the settings for as long as it runs.
   */
  suspend fun start(switches: LaunchSwitches) {
    // Reports carry the Support ID, the same random ID RevenueCat has.
    crashReporter.value.setUser(membership.value.appUserId)
    membership.value.start()
    // A UI automation run counts nothing.
    analyticsRun.value.setAutomation(switches.automation)
    analyticsRun.value.start()
    reviewPrompter.value.setAutomation(switches.automation)
    // The store screenshots show everything owned: no price, lock or watermark.
    if (switches.ownsEverything) {
      standingOverride.value.set(StandingPreset.Owner.standing(clock.todayIn(timeZone)))
    }
    remoteConfig.value.start()
    appOpened.value.start()
    // Reading it builds it, which starts it watching the shelf for parts that are not ready.
    prepareParts.value
    shelfUpkeep.value.start()
    soundEffects.value.prepare()
    combine(settings.value.settings, membership.value.standing) { stored, standing -> stored.sounds(standing::owns) }
      .distinctUntilChanged()
      .collect { soundEffects.value.use(it) }
  }
}
