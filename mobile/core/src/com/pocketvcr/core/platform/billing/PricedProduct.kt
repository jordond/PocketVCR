package com.pocketvcr.core.platform.billing

import com.pocketvcr.core.model.store.DisplayPrice
import com.pocketvcr.core.model.store.ProductId

internal data class PricedProduct(
  val id: ProductId,
  val price: DisplayPrice,
)
