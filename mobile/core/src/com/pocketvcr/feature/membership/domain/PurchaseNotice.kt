package com.pocketvcr.feature.membership.domain

internal enum class PurchaseNotice(
  val retry: Boolean,
) {
  OnHold(retry = false),
  Network(retry = true),
  Store(retry = true),
  NotAllowed(retry = false),
  Unavailable(retry = false),
}
