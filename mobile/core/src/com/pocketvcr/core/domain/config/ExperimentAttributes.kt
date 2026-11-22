package com.pocketvcr.core.domain.config

import kotlin.jvm.JvmInline

/** An experiment's key, as the server names it in a served assignment. */
@JvmInline
value class ExperimentKey(
  val value: String,
) {
  /** The attribute an arm of this experiment is reported under: `exp_<key>`. */
  val attribute: String get() = "exp_$value"
}

/** The arm of an experiment an install is in. */
@JvmInline
value class ExperimentVariant(
  val value: String,
)

/**
 * Where the app says which arms of the server's experiments it is in, so purchases can be told
 * apart by arm: RevenueCat's subscriber attributes on the phones, nothing on desktop and web. It only
 * sets: an arm once reported stays, so a customer who leaves an experiment (by buying, say) keeps the
 * arm it bought in.
 */
interface ExperimentAttributes {
  /** False where nothing is sold, or while billing is not configured: then nothing is set. */
  val ready: Boolean

  /** Sets the attribute of each experiment to its arm. */
  fun set(arms: Map<ExperimentKey, ExperimentVariant>)
}
