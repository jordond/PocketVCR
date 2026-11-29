package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.model.app.AppPlatform
import com.pocketvcr.core.platform.app.AppInfo
import com.pocketvcr.core.platform.storage.PersistedFactory
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

internal enum class BillingEnvironment {
  // Products that exist only in the dashboard, and no money.
  Test,

  // A release build always sells from it.
  Platform,
}

/**
 * Read once at start, since RevenueCat is configured once per process, so a change applies next launch.
 */
internal interface BillingEnvironmentChoice {
  /**
   * False in a release build, and on desktop and web.
   */
  val available: Boolean

  /**
   * [BillingEnvironment.Test] while none was made.
   */
  val environment: Flow<BillingEnvironment>

  /**
   * Ignored where not [available].
   */
  suspend fun choose(environment: BillingEnvironment)
}

private const val FileName = "billing_store"

private val Selling = setOf(AppPlatform.Android, AppPlatform.Ios)

@Serializable
private data class BillingEnvironmentRecord(
  @SerialName("store")
  val environment: BillingEnvironment = BillingEnvironment.Test,
)

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
internal class DefaultBillingEnvironmentChoice(
  appInfo: AppInfo,
  persisted: PersistedFactory,
) : BillingEnvironmentChoice {
  private val kept = persisted.create(FileName, BillingEnvironmentRecord.serializer(), BillingEnvironmentRecord())

  override val available: Boolean = appInfo.isDebugBuild && appInfo.platform in Selling

  override val environment: Flow<BillingEnvironment> = kept.data.map { it.environment }

  override suspend fun choose(environment: BillingEnvironment) {
    if (!available) return
    kept.update { BillingEnvironmentRecord(environment) }
  }
}
