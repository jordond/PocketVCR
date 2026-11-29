package com.pocketvcr.core.model.config

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import kotlin.jvm.JvmInline
import kotlin.time.Instant

@Immutable
@Serializable
internal data class Promo(
  // A promo run again under a new id shows again to those who put the old one away.
  val id: PromoId,
  // A `StoreTarget` as text.
  val target: String,
  // `Placement` keys.
  val placements: List<String> = emptyList(),
  // A `PromoTag` key.
  val tag: String = PromoTag.None.key,
  // An `Audience` key.
  val audience: String = Audience.Anyone.key,
  val from: Instant? = null,
  // The end of the window, which is not in it.
  val to: Instant? = null,
  val dismissible: Boolean = true,
  // False: a tap that follows the promo puts it away. True: it stays until bought.
  val keepAfterTap: Boolean = false,
)

@JvmInline
@Serializable
internal value class PromoId(
  val value: String,
)
