package com.pocketvcr.feature.library.ui.shelf

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.config.PromoId

/**
 * Carries "New" for a promo, fresh until the store has been opened.
 */
@Immutable
internal data class StoreButton(
  val promo: PromoId? = null,
  val fresh: Boolean = false,
)
