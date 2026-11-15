package com.pocketvcr.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.pocketvcr.core.domain.settings.DeckStyle
import com.pocketvcr.ui.theme.Palette

/** The cut of a hardware key's cap. */
enum class KeyShape {
  /** The Rental's: a cap with soft corners. */
  Soft,

  /** A piano key, which latches further down than the others travel. */
  Piano,
  Pill,
  Square,
}

/** How a set's keys are drawn. */
@Immutable
class KeySkin(
  val cap: Color,
  val capPressed: Color,
  /** What shows under the cap, which it travels down onto. */
  val lip: Color,
  val outline: Color,
  val ink: Color,
  val inkOff: Color,
  val lightOn: Color,
  val lightOff: Color,
  val shape: KeyShape = KeyShape.Soft,
  /** How far the key travels, as a share of the Rental's travel. */
  val travel: Float = 1f,
) {
  fun with(
    cap: Color,
    ink: Color = this.ink,
  ): KeySkin = KeySkin(cap, capPressed, lip, outline, ink, inkOff, lightOn, lightOff, shape, travel)
}

/** What stands on a television in place of the Rental's aerial. */
enum class TelevisionTop {
  Aerial,
  None,

  /** A carry handle. */
  Handle,

  /** A lamp that is lit while the tape plays. */
  Tally,
}

/** What a television stands on. */
enum class TelevisionStand {
  Feet,
  Legs,

  /** Nothing: it is one box with the deck under it. */
  Joined,

  /** The hinge of a flip-out screen. */
  Hinge,

  /** A rack's screws, one in each corner. */
  Screws,
}

/** What is in the strip under a television's screen besides the name and the power light. */
enum class TelevisionChin {
  Speaker,

  /** Two dials on a plate. */
  Dials,

  /** Speaker slots and three front sockets. */
  Sockets,
}

@Immutable
class TelevisionSkin(
  val body: Color,
  val detail: Color,
  val print: Color,
  /** Null for the theme's primary, which is the Rental's. */
  val lightOn: Color? = null,
  val lightOff: Color = HardwareColors.powerLightOff,
  /** Null for the theme's primary, which is the Rental's. */
  val shadow: Color? = null,
  val top: TelevisionTop = TelevisionTop.Aerial,
  val stand: TelevisionStand = TelevisionStand.Feet,
  val chin: TelevisionChin = TelevisionChin.Speaker,
  /** The plate behind the chin, or null for none. */
  val plate: Color? = null,
  /** A tube with rounder corners than the Rental's. */
  val roundTube: Boolean = false,
)

/** What covers a deck's well, and so how the cassette goes in. */
enum class WellCover {
  /** A smoked lid hinged at the rear. */
  Lid,

  /** The lid, on a carriage that rests popped up and clunks down as it shuts. */
  Carriage,

  /** A window with a flap along its top that lifts. */
  Flap,

  /** A door hinged on its left edge. */
  Door,

  /** A slatted shutter that slides up. */
  Shutter,
}

/** How a deck shows its counter. */
enum class CounterStyle {
  Digits,

  /** Four mechanical drums that roll over. */
  Drums,
}

/** What is in a deck's brand strip besides the name and its light. */
enum class DeckStrip {
  Plain,

  /** A record button and a zoom rocker. They are drawn and do nothing. */
  Camera,

  /** Two level meters, which move while the tape plays. */
  Meters,
}

@Immutable
class DeckSkin(
  val face: Color,
  val bevel: Color,
  val wellFrame: Color,
  val cover: WellCover,
  val displayGround: Color,
  val displayGlow: Color,
  val keys: KeySkin,
  val print: Color,
  val lightOn: Color,
  val lightOff: Color,
  /** The play key's, where it differs from the rest. */
  val playKeys: KeySkin = keys,
  val counter: CounterStyle = CounterStyle.Digits,
  val strip: DeckStrip = DeckStrip.Plain,
  /** The solid part of a cover that has one: a flap. */
  val coverPanel: Color = bevel,
  /** A strip down each side of the face, as wood cheeks are, or null for none. */
  val cheeks: Color? = null,
  val feet: Boolean = true,
  /** A screw in each corner of the face, as a rack unit has. */
  val screws: Boolean = false,
)

@Immutable
class RemoteSkin(
  val body: Color,
  val outline: Color,
  val detail: Color,
  val print: Color,
  /** The words beside the keys. */
  val label: Color,
  val led: Color,
  val displayGround: Color,
  val displayGlow: Color,
  val keys: KeySkin,
  val meterOn: Color,
  val meterOff: Color,
  val stepKeys: KeySkin = keys,
  val speedKeys: KeySkin = keys,
  val resetKeys: KeySkin = keys,
)

/**
 * One deck pack's hardware: how the television, the deck and the remote are drawn. Every set has
 * the same slots and the same controls, in its own clothes.
 */
@Immutable
class HardwareSet(
  val television: TelevisionSkin,
  val deck: DeckSkin,
  val remote: RemoteSkin,
)

/** The set the television, the deck and the remote under it are drawn in. The Rental unless one is given. */
val LocalHardwareSet: ProvidableCompositionLocal<HardwareSet> = staticCompositionLocalOf { RentalSet }

/** The keys of the hardware a key is on. The deck and the remote each give their own. */
internal val LocalKeySkin: ProvidableCompositionLocal<KeySkin> = staticCompositionLocalOf { RentalKeys }

val DeckStyle.hardware: HardwareSet
  get() =
    when (this) {
      DeckStyle.Rental -> RentalSet
      DeckStyle.RecRoom -> RecRoomSet
      DeckStyle.Combo -> ComboSet
      DeckStyle.Camcorder -> CamcorderSet
      DeckStyle.EditBay -> EditBaySet
    }

private val RentalKeys =
  KeySkin(
    cap = HardwareColors.shellRaised,
    capPressed = HardwareColors.shellDetail,
    lip = HardwareColors.slot,
    outline = HardwareColors.shellOutline,
    ink = HardwareColors.hub,
    inkOff = HardwareColors.shellEmboss,
    lightOn = HardwareColors.displayGlow,
    lightOff = HardwareColors.shellDetail,
  )

private val RentalSet =
  HardwareSet(
    television =
      TelevisionSkin(
        body = HardwareColors.televisionBody,
        detail = HardwareColors.televisionDetail,
        print = HardwareColors.powerLightOff,
      ),
    deck =
      DeckSkin(
        face = HardwareColors.deckFace,
        bevel = HardwareColors.shellDetail,
        wellFrame = HardwareColors.shellDetail,
        cover = WellCover.Lid,
        displayGround = HardwareColors.displayGround,
        displayGlow = HardwareColors.displayGlow,
        keys = RentalKeys,
        print = HardwareColors.panelPrint,
        lightOn = HardwareColors.displayGlow,
        lightOff = HardwareColors.shellDetail,
      ),
    remote =
      RemoteSkin(
        body = HardwareColors.deckFace,
        outline = HardwareColors.shellOutline,
        detail = HardwareColors.shellDetail,
        print = HardwareColors.panelPrint,
        label = HardwareColors.hub,
        led = HardwareColors.remoteLed,
        displayGround = HardwareColors.displayGround,
        displayGlow = HardwareColors.displayGlow,
        keys = RentalKeys,
        meterOn = HardwareColors.displayGlow,
        meterOff = HardwareColors.shellDetail,
      ),
  )

private val CreamKeys =
  KeySkin(
    cap = HardwareColors.creamKey,
    capPressed = HardwareColors.silverShade,
    lip = HardwareColors.woodDark,
    outline = HardwareColors.woodDark,
    ink = HardwareColors.woodDark,
    inkOff = HardwareColors.silverShade,
    lightOn = HardwareColors.lampRed,
    lightOff = HardwareColors.lampDim,
    shape = KeyShape.Piano,
    travel = 1.25f,
  )

private val RecRoomSet =
  HardwareSet(
    television =
      TelevisionSkin(
        body = HardwareColors.woodgrain,
        detail = HardwareColors.woodDark,
        print = HardwareColors.woodDark,
        lightOn = HardwareColors.lampRed,
        lightOff = HardwareColors.lampDim,
        top = TelevisionTop.None,
        stand = TelevisionStand.Legs,
        chin = TelevisionChin.Dials,
        plate = HardwareColors.brass,
        roundTube = true,
      ),
    deck =
      DeckSkin(
        face = HardwareColors.silver,
        bevel = HardwareColors.silverShade,
        wellFrame = HardwareColors.silverShade,
        cover = WellCover.Carriage,
        displayGround = HardwareColors.amberWindowGround,
        displayGlow = HardwareColors.amberWindow,
        keys = CreamKeys,
        playKeys = CreamKeys.with(cap = HardwareColors.playOrange),
        print = HardwareColors.woodDark,
        lightOn = HardwareColors.lampRed,
        lightOff = HardwareColors.lampDim,
        counter = CounterStyle.Drums,
        cheeks = HardwareColors.woodgrain,
      ),
    remote =
      RemoteSkin(
        body = HardwareColors.silver,
        outline = HardwareColors.woodDark,
        detail = HardwareColors.silverShade,
        print = HardwareColors.woodDark,
        label = HardwareColors.woodDark,
        led = HardwareColors.lampRed,
        displayGround = HardwareColors.amberWindowGround,
        displayGlow = HardwareColors.amberWindow,
        keys = CreamKeys,
        resetKeys = CreamKeys.with(cap = HardwareColors.playOrange),
        meterOn = HardwareColors.lampRed,
        meterOff = HardwareColors.silverShade,
      ),
  )

private val PillKeys =
  KeySkin(
    cap = HardwareColors.creamKey,
    capPressed = HardwareColors.beigeShade,
    lip = HardwareColors.shell,
    outline = HardwareColors.shell,
    ink = HardwareColors.shell,
    inkOff = HardwareColors.beigeShade,
    lightOn = Palette.tealLight,
    lightOff = HardwareColors.beigeShade,
    shape = KeyShape.Pill,
  )

private val ComboSet =
  HardwareSet(
    television =
      TelevisionSkin(
        body = HardwareColors.beige,
        detail = HardwareColors.beigeShade,
        print = Palette.mutedOnPaper,
        lightOn = Palette.tealLight,
        lightOff = HardwareColors.beigeShade,
        shadow = Palette.teal,
        top = TelevisionTop.Handle,
        stand = TelevisionStand.Joined,
        chin = TelevisionChin.Sockets,
      ),
    deck =
      DeckSkin(
        face = HardwareColors.beige,
        bevel = HardwareColors.beigeShade,
        wellFrame = HardwareColors.beigeShade,
        cover = WellCover.Flap,
        displayGround = HardwareColors.displayGround,
        displayGlow = HardwareColors.displayGlow,
        keys = PillKeys,
        print = Palette.mutedOnPaper,
        lightOn = Palette.tealLight,
        lightOff = HardwareColors.beigeShade,
      ),
    remote =
      RemoteSkin(
        body = HardwareColors.beige,
        outline = HardwareColors.shell,
        detail = HardwareColors.beigeShade,
        print = Palette.mutedOnPaper,
        label = HardwareColors.shell,
        led = Palette.tealLight,
        displayGround = HardwareColors.displayGround,
        displayGlow = HardwareColors.displayGlow,
        keys = PillKeys,
        stepKeys = PillKeys.with(cap = Palette.teal, ink = Palette.white),
        speedKeys = PillKeys.with(cap = Palette.yellow),
        resetKeys = PillKeys.with(cap = Palette.magenta, ink = Palette.white),
        meterOn = Palette.teal,
        meterOff = HardwareColors.beigeShade,
      ),
  )

private val CameraKeys =
  KeySkin(
    cap = HardwareColors.shellRaised,
    capPressed = HardwareColors.shellDetail,
    lip = HardwareColors.slot,
    outline = HardwareColors.shellOutline,
    ink = HardwareColors.hub,
    inkOff = HardwareColors.shellEmboss,
    lightOn = Palette.yellow,
    lightOff = HardwareColors.shellDetail,
  )

private val CamcorderSet =
  HardwareSet(
    television =
      TelevisionSkin(
        body = HardwareColors.shell,
        detail = HardwareColors.shellEmboss,
        print = HardwareColors.panelPrint,
        lightOn = HardwareColors.lampRed,
        lightOff = HardwareColors.shellDetail,
        shadow = Palette.yellow,
        top = TelevisionTop.None,
        stand = TelevisionStand.Hinge,
      ),
    deck =
      DeckSkin(
        face = HardwareColors.studioGrey,
        bevel = HardwareColors.shellEmboss,
        wellFrame = HardwareColors.shell,
        cover = WellCover.Door,
        displayGround = HardwareColors.oliveDisplayGround,
        displayGlow = HardwareColors.oliveDisplay,
        keys = CameraKeys,
        print = HardwareColors.hub,
        lightOn = HardwareColors.lampRed,
        lightOff = HardwareColors.shell,
        strip = DeckStrip.Camera,
      ),
    remote =
      RemoteSkin(
        body = HardwareColors.shell,
        outline = HardwareColors.shellOutline,
        detail = HardwareColors.shellDetail,
        print = HardwareColors.panelPrint,
        label = HardwareColors.hub,
        led = Palette.yellow,
        displayGround = HardwareColors.oliveDisplayGround,
        displayGlow = HardwareColors.oliveDisplay,
        keys =
          KeySkin(
            cap = HardwareColors.shellRaised,
            capPressed = HardwareColors.shellDetail,
            lip = HardwareColors.slot,
            outline = HardwareColors.shellOutline,
            ink = HardwareColors.hub,
            inkOff = HardwareColors.shellEmboss,
            lightOn = Palette.yellow,
            lightOff = HardwareColors.shellDetail,
            travel = 0.5f,
          ),
        meterOn = Palette.yellow,
        meterOff = HardwareColors.shellDetail,
      ),
  )

private val SquareKeys =
  KeySkin(
    cap = HardwareColors.shellRaised,
    capPressed = HardwareColors.shellDetail,
    lip = HardwareColors.slot,
    outline = HardwareColors.shellOutline,
    ink = HardwareColors.hub,
    inkOff = HardwareColors.shellEmboss,
    lightOn = HardwareColors.amberDisplay,
    lightOff = HardwareColors.shellDetail,
    shape = KeyShape.Square,
  )

private val EditBaySet =
  HardwareSet(
    television =
      TelevisionSkin(
        body = HardwareColors.rackMonitor,
        detail = HardwareColors.shell,
        print = HardwareColors.shell,
        lightOn = HardwareColors.lampRed,
        lightOff = HardwareColors.lampDim,
        shadow = Palette.inkSoft,
        top = TelevisionTop.Tally,
        stand = TelevisionStand.Screws,
      ),
    deck =
      DeckSkin(
        face = HardwareColors.studioPanel,
        bevel = HardwareColors.silverShade,
        wellFrame = HardwareColors.shell,
        cover = WellCover.Shutter,
        displayGround = HardwareColors.amberDisplayGround,
        displayGlow = HardwareColors.amberDisplay,
        keys = SquareKeys,
        print = HardwareColors.shell,
        lightOn = HardwareColors.amberDisplay,
        lightOff = HardwareColors.silverShade,
        strip = DeckStrip.Meters,
        feet = false,
        screws = true,
      ),
    remote =
      RemoteSkin(
        body = HardwareColors.studioPanel,
        outline = HardwareColors.shell,
        detail = HardwareColors.silverShade,
        print = HardwareColors.shell,
        label = HardwareColors.shell,
        led = HardwareColors.lampRed,
        displayGround = HardwareColors.amberDisplayGround,
        displayGlow = HardwareColors.amberDisplay,
        keys = SquareKeys,
        meterOn = HardwareColors.amberDisplay,
        meterOff = HardwareColors.silverShade,
      ),
  )
