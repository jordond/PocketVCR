package com.pocketvcr.feature.config.data

import co.touchlab.kermit.Logger
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.config.Assignment
import com.pocketvcr.core.domain.config.ExperimentAttributes
import com.pocketvcr.core.domain.config.ExperimentKey
import com.pocketvcr.core.domain.config.ExperimentVariant
import com.pocketvcr.core.domain.membership.MembershipRepository
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.platform.store.StoreFactory
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable

private val Log = Logger.withTag("ExperimentReporter")

/** The store of the arms last set, by experiment key, so an arm is not set again while it holds. */
internal const val ReportedArmsStore = "experiment_arms"

@Serializable
internal data class ReportedArms(
  val arms: Map<String, String> = emptyMap(),
)

/**
 * Reports the arms the server put this install in as attributes, `exp_<key>` to the variant.
 * It only sets, and only what is new or changed. An experiment no longer served keeps its attribute:
 * an install drops out of an experiment when it leaves the audience, by buying the membership a
 * guests-only test is for, say, or when the experiment is switched off to conclude it, and those are
 * the customers whose arm matters. Nothing is set where the store is closed or before billing
 * is configured, and what was set is remembered only once it was, so an arm missed is set on the next
 * report.
 */
@SingleIn(AppScope::class)
@Inject
internal class ExperimentReporter(
  stores: StoreFactory,
  private val attributes: ExperimentAttributes,
  private val membership: MembershipRepository,
) {
  private val store = stores.create(ReportedArmsStore, ReportedArms.serializer(), ReportedArms())

  private val lock = Mutex()

  suspend fun report(assignments: List<Assignment>) {
    if (!membership.storeOpen || !attributes.ready) return
    lock.withLock {
      nullOnFailure(Log, "Could not report the experiment arms") {
        val reported = store.data.first().arms
        val changed = assignments.filter { reported[it.key] != it.variant }
        if (changed.isNotEmpty()) {
          attributes.set(changed.associate { ExperimentKey(it.key) to ExperimentVariant(it.variant) })
          store.update { ReportedArms(it.arms + changed.associate { arm -> arm.key to arm.variant }) }
        }
      }
    }
  }
}
