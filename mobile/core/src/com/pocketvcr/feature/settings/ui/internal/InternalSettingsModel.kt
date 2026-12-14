package com.pocketvcr.feature.settings.ui.internal

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.analytics.UsageCounts
import com.pocketvcr.core.data.config.ApiServer
import com.pocketvcr.core.data.config.ConfigContextSource
import com.pocketvcr.core.data.config.RemoteConfigOverride
import com.pocketvcr.core.data.config.RemoteConfigRepository
import com.pocketvcr.core.data.config.StoreDisplayRepository
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.data.membership.StandingOverride
import com.pocketvcr.core.data.settings.CrashReportsRepository
import com.pocketvcr.core.data.settings.SettingsRepository
import com.pocketvcr.core.data.tape.TapeRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.holiday.HolidayTheme
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.analytics.AnalyticsStatus
import com.pocketvcr.core.model.app.ServerAddress
import com.pocketvcr.core.model.holiday.HolidaySeasonOverride
import com.pocketvcr.core.model.membership.ItemHolding
import com.pocketvcr.core.model.membership.Standing
import com.pocketvcr.core.model.membership.StandingPreset
import com.pocketvcr.core.model.membership.with
import com.pocketvcr.core.model.settings.AppSettings
import com.pocketvcr.core.model.store.StoreItem
import com.pocketvcr.core.model.tape.TapeCase
import com.pocketvcr.core.platform.app.AppInfo
import com.pocketvcr.core.platform.billing.BillingEnvironment
import com.pocketvcr.core.platform.billing.BillingEnvironmentChoice
import dev.stateholder.extensions.viewmodel.UiStateViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock

/**
 * What is owned is forced through [StandingOverride], which refuses every write in a release build.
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
  private val server: ApiServer,
  private val contexts: ConfigContextSource,
  private val billingEnvironment: BillingEnvironmentChoice,
  private val crashReports: CrashReportsRepository,
  private val usageCounts: UsageCounts,
  private val tapes: TapeRepository,
  private val holidayTheme: HolidayTheme,
) : UiStateViewModel<InternalSettingsModel.State, InternalSettingsModel.Event>(
    State(
      standing = membership.standing.value,
      overriding = override.standing.value != null,
      debugBuild = appInfo.isDebugBuild,
    ),
  ) {
  init {
    membership.standing.mergeState { state, standing -> state.copy(standing = standing) }
    override.standing.mergeState { state, forced -> state.copy(overriding = forced != null) }
    if (billingEnvironment.available) {
      billingEnvironment.environment.mergeState { state, environment -> state.copy(billingEnvironment = environment) }
    }
    if (crashReports.available && appInfo.isDebugBuild) {
      crashReports.inDebugBuilds.mergeState { state, on -> state.copy(crashReportsInDebugBuilds = on) }
    }
    if (usageCounts.available) {
      combine(usageCounts.inDebugBuilds, usageCounts.status) { on, status -> UsageCountsState(on, status) }
        .mergeState { state, counts -> state.copy(usageCounts = counts) }
    }
    if (appInfo.isDebugBuild) holidayTheme.override.mergeState { state, forced -> state.copy(holidaySeason = forced) }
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
      ) { sync, chosen, id -> ServerState.of(sync, chosen, server.builtIn, zone(), id) }
        .mergeState { state, server -> state.copy(server = server) }
    }
  }

  /**
   * Turned on, the override starts as what the store says, so nothing changes until an item does.
   */
  fun setOverriding(on: Boolean) = override.set(membership.standing.value.takeIf { on })

  /**
   * Kept for the next launch: RevenueCat is configured once a run.
   */
  fun setTestStore(on: Boolean) {
    viewModelScope.launch {
      billingEnvironment.choose(
        if (on) BillingEnvironment.Test else BillingEnvironment.Platform,
      )
    }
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

  /**
   * Forces the holiday season for the run, so the theme can be checked in July and hidden in December. Does
   * nothing in a release build.
   */
  fun useHolidaySeason(override: HolidaySeasonOverride) {
    if (appInfo.isDebugBuild) holidayTheme.setOverride(override)
  }

  fun fetchNow() {
    viewModelScope.launch { remoteConfig.refresh() }
  }

  /**
   * Null is production. Text that is not an address is refused, and said so.
   */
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
   * Keeps the values that are not Settings' own: whether the intro was seen and the dates were read, and
   * the usage counts' switch, its notice and this screen's switch for them, so a reset erases nothing on
   * the server and shows no notice again.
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

  fun setUsageCountsInDebugBuilds(on: Boolean) {
    viewModelScope.launch { usageCounts.setInDebugBuilds(on) }
  }

  fun sendUsageCountsNow() = usageCounts.sendNow()

  fun replayFirstLaunch() {
    viewModelScope.launch {
      settings.update { it.copy(introSeen = false) }
      emit(Event.Done(Notice.FirstLaunchReplays))
    }
  }

  fun putEveryTapeIn(case: TapeCase) {
    viewModelScope.launch {
      tapes.tapes.first().forEach { tape ->
        tapes.relabel(tape.id, tape.name, tape.sleeve, tape.sleeveStyle, case, tape.stickers)
      }
      emit(Event.Done(if (case == TapeCase.Clamshell) Notice.TapesCased else Notice.TapesSleeved))
    }
  }

  fun copyInstallId() {
    val read = state.value.server?.installId as? InstallIdRead.Read ?: return
    emit(Event.Copy(read.id.value, Notice.InstallIdCopied))
  }

  fun copyAnalyticsId() {
    val id =
      state.value.usageCounts
        ?.status
        ?.id ?: return
    emit(Event.Copy(id, Notice.AnalyticsIdCopied))
  }

  fun copyDiagnostics() = emit(Event.Copy(diagnostics(), Notice.DiagnosticsCopied))

  // For a bug report, so it is plain text and not translated.
  private fun diagnostics(): String =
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
    val standing: Standing,
    val overriding: Boolean,
    /**
     * Store the next launch sells from. Null where it cannot be chosen (a release build, desktop, web).
     */
    val billingEnvironment: BillingEnvironment? = null,
    /**
     * Null where there is no way to preview one (a release build).
     */
    val storeDisplay: StoreDisplayPreset? = null,
    /**
     * Null where it cannot be changed (a release build).
     */
    val server: ServerState? = null,
    /**
     * Null where it cannot send (desktop, web and a release build).
     */
    val crashReportsInDebugBuilds: Boolean? = null,
    /**
     * Null where nothing is counted (desktop and web).
     */
    val usageCounts: UsageCountsState? = null,
    /**
     * In a release build the usage counts need no second switch, so the screen shows none.
     */
    val debugBuild: Boolean,
    /**
     * Null where it cannot be forced (a release build).
     */
    val holidaySeason: HolidaySeasonOverride? = null,
  )

  @Immutable
  internal data class UsageCountsState(
    val inDebugBuilds: Boolean,
    val status: AnalyticsStatus,
  )

  internal enum class Notice {
    SettingsReset,
    FirstLaunchReplays,
    TapesCased,
    TapesSleeved,
    FlyersForgotten,
    ServerNotAnAddress,
    TestEventSent,
    CrashReportsOff,
    InstallIdCopied,
    AnalyticsIdCopied,
    DiagnosticsCopied,
  }

  internal sealed interface Event {
    data class Done(
      val notice: Notice,
    ) : Event

    /**
     * [notice] says so once [text] is on the clipboard.
     */
    data class Copy(
      val text: String,
      val notice: Notice,
    ) : Event
  }

  private companion object {
    const val NoValue = "none"
    val Log = Logger.withTag("InternalSettings")
  }
}
