package com.pocketvcr.core.model.store

internal enum class BillingFailure {
  // This platform has no store, or the product is not on sale.
  Unavailable,

  // The device or the account may not buy, for example under parental controls.
  NotAllowed,
  Network,
  Store,
}
