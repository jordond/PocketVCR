package com.pocketvcr.core.data.config

import co.touchlab.kermit.Logger
import com.pocketvcr.core.data.membership.MembershipRepository
import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.ktx.nullOnFailure
import com.pocketvcr.core.model.config.Assignment
import com.pocketvcr.core.platform.billing.ExperimentAttributes
import com.pocketvcr.core.platform.storage.PersistedFactory
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable

private val Log = Logger.withTag("ExperimentReporter")

private const val ReportedArmsFile = "experiment_arms"

@Serializable
private data class ReportedArms(
  val arms: Map<String, String> = emptyMap(),
)

/**
 * Reports the arms the server put this install in as attributes, `exp_<key>` to the variant. It only
 * sets, and only what differs from the arms last set, stored by experiment key. An experiment no
 * longer served keeps its attribute: an install drops out of an experiment when it leaves the
 * audience (by buying the membership a guests-only test is for) or when the experiment is switched
 * off to conclude it, and those are the customers whose arm matters. Nothing is set where the store
 * is closed or before billing is configured, and an arm is remembered only once it was set, so a
 * missed arm is set on the next report.
 */
@SingleIn(AppScope::class)
@Inject
internal class ExperimentReporter(
  persisted: PersistedFactory,
  private val attributes: ExperimentAttributes,
  private val membership: MembershipRepository,
) {
  private val store = persisted.create(ReportedArmsFile, ReportedArms.serializer(), ReportedArms())

  private val lock = Mutex()

  suspend fun report(assignments: List<Assignment>) {
    if (!membership.storeOpen || !attributes.ready) return
    lock.withLock {
      nullOnFailure(Log, "Could not report the experiment arms") {
        val reported = store.data.first().arms
        val changed = assignments.filter { reported[it.key.value] != it.variant.value }
        if (changed.isNotEmpty()) {
          attributes.set(changed.associate { it.key to it.variant })
          store.update { ReportedArms(it.arms + changed.associate { arm -> arm.key.value to arm.variant.value }) }
        }
      }
    }
  }
}
