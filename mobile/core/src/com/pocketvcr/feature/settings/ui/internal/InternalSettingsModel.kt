package com.pocketvcr.feature.settings.ui.internal

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.analytics.AnalyticsStatus
import com.pocketvcr.core.domain.analytics.UsageCounts
import com.pocketvcr.core.domain.config.ConfigContextSource
import com.pocketvcr.core.domain.config.ConfigServer
import com.pocketvcr.core.domain.config.RemoteConfigOverride
import com.pocketvcr.core.domain.config.RemoteConfigRepository
import com.pocketvcr.core.domain.config.ServerAddress
import com.pocketvcr.core.domain.config.StoreDisplayRepository
import com.pocketvcr.core.domain.crash.CrashReports
import com.pocketvcr.core.domain.membership.ItemHolding
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.domain.membership.Standing
import com.pocketvcr.core.domain.membership.StandingOverride
import com.pocketvcr.core.domain.membership.StandingPreset
import com.pocketvcr.core.domain.membership.with
import com.pocketvcr.core.domain.settings.AppSettings
import com.pocketvcr.core.domain.settings.SettingsRepository
import com.pocketvcr.core.domain.store.StoreItem
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.platform.app.AppInfo
import com.pocketvcr.core.platform.billing.BillingStore
import com.pocketvcr.core.platform.billing.BillingStoreChoice
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

/**
 * A development build's switches (screens.md section 10j, D184). What is owned is forced through
 * [StandingOverride], which refuses every write in a release build.
 */
@Inject
@ContributesIntoMap(AppScope::class, binding<ViewModel>())
@ViewModelKey
internal class InternalSettingsModel(
  private val settings: SettingsRepository,
  private val membership: MembershipRepository,
  private val override: StandingOverride,
  private val appInfo: AppInfo,
  private val clock: Clock,
  private val zone: () -> TimeZone,
  private val displayOverride: RemoteConfigOverride,
  private val storeDisplay: StoreDisplayRepository,
  private val remoteConfig: RemoteConfigRepository,
  private val server: ConfigServer,
  private val contexts: ConfigContextSource,
  private val billingStore: BillingStoreChoice,
  private val crashReports: CrashReports,
  private val usageCounts: UsageCounts,
) : UiStateViewModel<InternalSettingsModel.State, InternalSettingsModel.Event>(
    State(standing = membership.standing.value, overriding = override.standing.value != null),
  ) {
  init {
    membership.standing.mergeState { state, standing -> state.copy(standing = standing) }
    override.standing.mergeState { state, forced -> state.copy(overriding = forced != null) }
    if (billingStore.available) {
      billingStore.store.mergeState { state, store -> state.copy(billingStore = store) }
    }
    if (crashReports.available && appInfo.isDebugBuild) {
      crashReports.inDebugBuilds.mergeState { state, on -> state.copy(crashReportsInDebugBuilds = on) }
    }
    if (usageCounts.available) {
      combine(usageCounts.inDebugBuilds, usageCounts.status) { on, status -> UsageCountsState(on, status) }
        .mergeState { state, counts -> state.copy(usageCounts = counts) }
    }
    if (displayOverride.available) {
      // The override is held for the run only, so a screen opened again finds the preset it was left on.
      val current = StoreDisplayPreset.entries.firstOrNull { presetConfig(it) == displayOverride.config.value }
      updateState { it.copy(storeDisplay = current ?: StoreDisplayPreset.Default) }
    }
    if (server.available) {
      // Read through the fetch's own context, so the id shown is the one sent, made by the first read if no fetch has.
      val installId =
        flow {
          emit(InstallIdRead.Unread)
          val id = nullOnFailure(Log, "Could not read the install id") { contexts.current().installId }
          emit(id?.let(InstallIdRead::Read) ?: InstallIdRead.Failed)
        }
      combine(
        remoteConfig.sync,
        server.chosen,
        installId,
      ) { sync, chosen, id -> ServerState.of(sync, chosen, zone(), id) }
        .mergeState { state, server -> state.copy(server = server) }
    }
  }

  /** Turned on, the override starts as what the store says, so nothing changes until an item does. */
  fun setOverriding(on: Boolean) = override.set(membership.standing.value.takeIf { on })

  /** Kept for the next launch: RevenueCat is configured once a run. */
  fun setTestStore(on: Boolean) {
    viewModelScope.launch { billingStore.choose(if (on) BillingStore.Test else BillingStore.Platform) }
  }

  fun usePreset(preset: StandingPreset) = override.set(preset.standing(today()))

  fun setHolding(
    item: StoreItem,
    holding: ItemHolding,
  ) = override.set(membership.standing.value.with(item, holding, today()))

  fun useStoreDisplay(preset: StoreDisplayPreset) {
    if (!displayOverride.available) return
    displayOverride.set(presetConfig(preset))
    updateState { it.copy(storeDisplay = preset) }
  }

  fun forgetFlyers() {
    viewModelScope.launch {
      storeDisplay.forget()
      emit(Event.Done(Notice.FlyersForgotten))
    }
  }

  /** Asks the server now, however recent its last answer. */
  fun fetchNow() {
    viewModelScope.launch { remoteConfig.refresh() }
  }

  /** [typed] as the server to ask, or production for null. Text that is not an address is refused, and said so. */
  fun chooseServer(typed: String?) {
    if (!server.available) return
    val address = typed?.let(ServerAddress::parse)
    viewModelScope.launch {
      if (typed != null && address == null) {
        emit(Event.Done(Notice.ServerNotAnAddress))
      } else {
        remoteConfig.useServer(address)
      }
    }
  }

  private fun presetConfig(preset: StoreDisplayPreset) =
    StoreDisplayPresets.config(preset, membership.stocked, membership.standing.value)

  /**
   * The values that are not Settings' own stay: whether the intro was seen and the dates were read, and
   * the usage counts' switch, its notice and this screen's switch for them, so a reset erases nothing
   * on the server and shows no notice again.
   */
  fun resetSettings() {
    viewModelScope.launch {
      settings.update {
        AppSettings(
          introSeen = it.introSeen,
          recordedDatesRead = it.recordedDatesRead,
          usageCounts = it.usageCounts,
          usageCountsNoticeShown = it.usageCountsNoticeShown,
          usageCountsInDebugBuilds = it.usageCountsInDebugBuilds,
        )
      }
      emit(Event.Done(Notice.SettingsReset))
    }
  }

  fun setCrashReportsInDebugBuilds(on: Boolean) = crashReports.setInDebugBuilds(on)

  fun sendTestEvent() {
    crashReports.sendTestEvent()
    val sending = crashReports.on.value && crashReports.inDebugBuilds.value
    emit(Event.Done(if (sending) Notice.TestEventSent else Notice.CrashReportsOff))
  }

  /** In a release build the usage counts need no second switch, so the screen shows none. */
  val debugBuild: Boolean get() = appInfo.isDebugBuild

  fun setUsageCountsInDebugBuilds(on: Boolean) {
    viewModelScope.launch { usageCounts.setInDebugBuilds(on) }
  }

  /** Writes what is waiting and sends the queue now, whatever the backoff says. */
  fun sendUsageCountsNow() = usageCounts.sendNow()

  fun replayFirstLaunch() {
    viewModelScope.launch {
      settings.update { it.copy(introSeen = false) }
      emit(Event.Done(Notice.FirstLaunchReplays))
    }
  }

  /** For a bug report, so it is plain text and not translated. */
  fun diagnostics(): String =
    listOf(
      "version" to (appInfo.version?.value ?: NoValue),
      "platform" to appInfo.platform.name,
      "debug build" to appInfo.isDebugBuild,
      "store open" to membership.storeOpen,
      "standing" to membership.standing.value.summary(),
      "override" to (override.standing.value?.summary() ?: NoValue),
    ).joinToString("\n") { (name, value) -> "$name: $value" }

  private fun Standing.summary(): String =
    "owned=${items.products()} holds=${holds.products()} memberSince=${memberSince ?: NoValue}"

  private fun Set<StoreItem>.products(): List<String> = map { it.product.value }

  private fun today(): LocalDate = clock.now().toLocalDateTime(zone()).date

  @Immutable
  internal data class State(
    /** What the app goes by: the override when there is one, and what the store says otherwise. */
    val standing: Standing,
    val overriding: Boolean,
    /** The store the next launch sells from, null where it cannot be chosen (a release build, desktop, web). */
    val billingStore: BillingStore? = null,
    /** The display document previewed, null where there is no way to preview one (a release build). */
    val storeDisplay: StoreDisplayPreset? = null,
    /** The server's answers and the address asked, null where it cannot be changed (a release build). */
    val server: ServerState? = null,
    /** Whether this debug build sends reports, null where it cannot (desktop, web and a release build). */
    val crashReportsInDebugBuilds: Boolean? = null,
    /** The usage counts' pipeline, null where nothing is counted (desktop and web). */
    val usageCounts: UsageCountsState? = null,
  )

  /** Whether this debug build counts, and what the pipeline has done since launch. */
  @Immutable
  internal data class UsageCountsState(
    val inDebugBuilds: Boolean,
    val status: AnalyticsStatus,
  )

  internal enum class Notice {
    SettingsReset,
    FirstLaunchReplays,
    FlyersForgotten,
    ServerNotAnAddress,
    TestEventSent,
    CrashReportsOff,
  }

  internal sealed interface Event {
    data class Done(
      val notice: Notice,
    ) : Event
  }

  private companion object {
    const val NoValue = "none"
    val Log = Logger.withTag("InternalSettings")
  }
}
