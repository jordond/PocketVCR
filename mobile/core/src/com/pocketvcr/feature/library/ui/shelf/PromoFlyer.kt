package com.pocketvcr.feature.library.ui.shelf

import androidx.compose.runtime.Immutable
import com.pocketvcr.core.model.config.PromoId
import com.pocketvcr.core.model.config.PromoTag
import com.pocketvcr.core.model.config.StoreTarget
import com.pocketvcr.core.model.store.DisplayPrice

@Immutable
internal data class PromoFlyer(
  val promo: PromoId,
  val target: StoreTarget,
  val tag: PromoTag,
  val price: DisplayPrice?,
  val dismissible: Boolean,
  val keepAfterTap: Boolean,
)
