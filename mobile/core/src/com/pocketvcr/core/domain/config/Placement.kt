package com.pocketvcr.core.domain.config

/** A surface that the display config can fill or switch off. */
enum class Placement(
  val key: String,
) {
  /** The round store button at the end of the shelf's foot strip. */
  ShelfButton("shelf_button"),

  /** The flyer over the shelf's tapes. */
  ShelfFlyer("shelf_flyer"),

  /** The offer on the copy's done step. */
  CopyReady("copy_ready"),

  /** The top of the store's own screen. Reserved: nothing reads it yet. */
  StoreTop("store_top"),
  ;

  companion object {
    fun of(key: String): Placement? = entries.firstOrNull { it.key == key }
  }
}

/** The shelf button's variants. Only the one on the foot is built. */
enum class ShelfButtonStyle(
  val key: String,
) {
  Foot("foot"),
  ;

  companion object {
    fun of(key: String): ShelfButtonStyle? = entries.firstOrNull { it.key == key }
  }
}

/** The short line a promo carries. The words are the app's own, so they are translated and in voice. */
enum class PromoTag(
  val key: String,
) {
  New("new"),
  Pick("pick"),
  Back("back"),
  None("none"),
  ;

  companion object {
    /** A tag this release does not know is no tag. */
    fun of(key: String): PromoTag = entries.firstOrNull { it.key == key } ?: None
  }
}

/** Who a promo is for. Checked on the device as well, since the standing changes while a document is kept. */
enum class Audience(
  val key: String,
) {
  Anyone("anyone"),
  Guest("guest"),
  Member("member"),
  ;

  companion object {
    /**
     * Null for an audience this release cannot name, which drops the promo: aimed at someone
     * unknown, it must not widen to everyone.
     */
    fun of(key: String): Audience? = entries.firstOrNull { it.key == key }
  }
}

fun StoreDisplay.enabled(placement: Placement): Boolean = placements[placement.key]?.enabled ?: true

/** The shelf button's style, the one on the foot when the document names none this release knows. */
val StoreDisplay.shelfButtonStyle: ShelfButtonStyle
  get() = placements[Placement.ShelfButton.key]?.style?.let(ShelfButtonStyle::of) ?: ShelfButtonStyle.Foot

/** The promo's typed fields, or null when its target or audience is one this release does not know. */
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
