package com.pocketvcr.core.model.store

import kotlin.jvm.JvmInline

@JvmInline
internal value class ProductId(
  val value: String,
)

/**
 * Names what a purchase unlocks, as the RevenueCat dashboard does.
 */
@JvmInline
internal value class EntitlementId(
  val value: String,
)

/**
 * Words a price as the store does for the customer's storefront, for example "$7.99".
 */
@JvmInline
internal value class DisplayPrice(
  val formatted: String,
)

/**
 * Holds the customer's anonymous ID in RevenueCat. Settings shows it as the Support ID, so a privacy request
 * can name the records it is about.
 */
@JvmInline
internal value class AppUserId(
  val value: String,
)
