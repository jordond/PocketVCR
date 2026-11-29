package com.pocketvcr.core.model.config

internal class ReadPromo(
  val promo: Promo,
  val target: StoreTarget,
  val audience: Audience,
  val tag: PromoTag,
)

internal fun Promo.read(): ReadPromo? {
  val target = StoreTarget.parse(target) ?: return null
  val audience = Audience.of(audience) ?: return null
  return ReadPromo(this, target, audience, PromoTag.of(tag))
}

internal fun Promo.on(placement: Placement): Boolean = placement.key in placements
