package com.pocketvcr.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.pocketvcr.core.domain.settings.DeckStyle
import com.pocketvcr.ui.theme.Motion
import com.pocketvcr.ui.theme.Palette
import kotlin.math.floor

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
  /** The cap of a key with nothing to do, where it differs from a pressed one's. */
  val capDead: Color = capPressed,
) {
  fun with(
    cap: Color = this.cap,
    ink: Color = this.ink,
    capPressed: Color = this.capPressed,
  ): KeySkin = KeySkin(cap, capPressed, lip, outline, ink, inkOff, lightOn, lightOff, shape, travel, capDead)
}

/** What stands on a television. No set has an aerial. */
enum class TelevisionTop {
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

  /** Speaker slots and three trim knobs. */
  Knobs,
}

/**
 * How a set's television turns between lying wide and standing tall. Every set turns its own way,
 * as each drops the tape its own way. An [easing] may go past 1, which is a set that
 * overshoots and settles.
 */
@Immutable
class TipMotion(
  val millis: Int,
  val easing: Easing,
) {
  companion object {
    /** Tips onto its side, wobbles and settles. */
    val Wobble = TipMotion(Motion.Slow, CubicBezierEasing(0.3f, 1.5f, 0.5f, 1f))

    /** Topples slow and heavy: it speeds up and stops hard. */
    val Topple = TipMotion(millis = 650, easing = CubicBezierEasing(0.7f, 0f, 0.9f, 0.6f))

    /** Swivels on the deck it stands on. */
    val Swivel = TipMotion(Motion.Slow, Motion.EaseOut)

    /** Twists on its hinge, with a little spring. */
    val Twist = TipMotion(millis = 500, easing = CubicBezierEasing(0.3f, 1.3f, 0.5f, 1f))

    /** Ratchets round in the rack, in four clicks. */
    val Ratchet = TipMotion(millis = 640, easing = stepped(steps = 4))
  }
}

/** An easing that holds and jumps on, [steps] times, the last jump landing at the end. */
internal fun stepped(steps: Int): Easing =
  Easing { fraction ->
    if (fraction >=
      1f
    ) {
      1f
    } else {
      floor(fraction * steps) / steps
    }
  }

/** The corners of a television's tube. */
enum class TubeShape {
  /** The Rental's rounded tube. */
  Rental,

  /** A rounder tube, as an old console's is. */
  Round,

  /** A flat panel with small corners, as a camcorder's screen is. */
  Flat,

  /** A monitor's tube, nearly square. */
  Monitor,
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
  val top: TelevisionTop = TelevisionTop.None,
  val stand: TelevisionStand = TelevisionStand.Feet,
  val chin: TelevisionChin = TelevisionChin.Speaker,
  /** The plate behind the chin, or null for none. */
  val plate: Color? = null,
  val tube: TubeShape = TubeShape.Rental,
  /** A dark surround between the body and the tube, or null for none. */
  val bezel: Color? = null,
  /** The body's outline, or null for the theme's large shape, which is the Rental's. */
  val shape: Shape? = null,
  /** The lamp on top, where it differs from the power light. */
  val lampOn: Color? = null,
  val lampOff: Color? = null,
  /** The screen is a camera's: its on-screen text has a battery gauge and stamps the tape's date. */
  val viewfinder: Boolean = false,
  val tip: TipMotion = TipMotion.Wobble,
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

  /** Hours, minutes, seconds and frames, as an edit deck counts. */
  Timecode,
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
  val footColor: Color = HardwareColors.slot,
  /** A screwed ear down each side of the face, as a rack unit has. */
  val ears: Boolean = false,
  /** Rewind and fast forward are drawn as the two halves of one jog wheel, after the play key. */
  val jogWheel: Boolean = false,
  /** The face's outline, or null for the theme's small shape, which is the Rental's. */
  val shape: Shape? = null,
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
) {
  /** The television and the deck are one box where the television stands straight on the deck ([LocalStacked]). */
  val joined: Boolean
    get() = television.stand == TelevisionStand.Joined
}

/** The set the television, the deck and the remote under it are drawn in. The Rental unless one is given. */
val LocalHardwareSet: ProvidableCompositionLocal<HardwareSet> = staticCompositionLocalOf { RentalSet }

/**
 * The television stands straight on the deck under it, at the deck's width, as it does in the
 * portrait player. A set that joins the two ([HardwareSet.joined]) then draws them as one box.
 */
val LocalStacked: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

/** The shape with square corners where one half of a joined box meets the other: at its top, or at its bottom. */
internal fun Shape.squared(top: Boolean): Shape =
  when {
    this !is CornerBasedShape -> this
    top -> copy(topStart = ZeroCornerSize, topEnd = ZeroCornerSize)
    else -> copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize)
  }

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
    lightOn = HardwareColors.lampDeep,
    lightOff = HardwareColors.silverShade,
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
        tube = TubeShape.Round,
        bezel = HardwareColors.shell,
        shape = RoundedCornerShape(10.dp),
        tip = TipMotion.Topple,
      ),
    deck =
      DeckSkin(
        face = HardwareColors.silver,
        bevel = HardwareColors.silverShade,
        wellFrame = HardwareColors.silverShade,
        cover = WellCover.Carriage,
        // A black window, with the mode in white over white drums.
        displayGround = HardwareColors.shellOutline,
        displayGlow = HardwareColors.hub,
        keys = CreamKeys,
        // The play key stays orange when it is down.
        playKeys = CreamKeys.with(cap = HardwareColors.playOrange, capPressed = HardwareColors.playOrange),
        print = HardwareColors.shell,
        lightOn = HardwareColors.lampRed,
        lightOff = HardwareColors.silverShade,
        counter = CounterStyle.Drums,
        cheeks = HardwareColors.woodgrain,
        footColor = HardwareColors.woodDark,
      ),
    remote =
      RemoteSkin(
        body = HardwareColors.silver,
        outline = HardwareColors.shellOutline,
        detail = HardwareColors.silverShade,
        print = HardwareColors.woodDark,
        label = HardwareColors.woodDark,
        led = HardwareColors.lampRed,
        displayGround = HardwareColors.amberWindowGround,
        displayGlow = HardwareColors.amberWindow,
        keys = CreamKeys,
        resetKeys = CreamKeys.with(cap = HardwareColors.playOrange, capPressed = HardwareColors.playOrange),
        meterOn = HardwareColors.lampDeep,
        meterOff = HardwareColors.silverShade,
        base = HardwareColors.woodgrain,
        shape = RoundedCornerShape(8.dp),
      ),
  )

private val PillKeys =
  KeySkin(
    cap = HardwareColors.beigeShade,
    capPressed = Palette.tealLight,
    lip = HardwareColors.shellOutline,
    outline = HardwareColors.shellOutline,
    ink = HardwareColors.shell,
    inkOff = HardwareColors.silverShade,
    lightOn = Palette.white,
    lightOff = HardwareColors.silverShade,
    shape = KeyShape.Pill,
  )

private val ComboSet =
  HardwareSet(
    television =
      TelevisionSkin(
        body = HardwareColors.beige,
        detail = HardwareColors.beigeShade,
        print = Palette.mutedOnPaper,
        lightOn = HardwareColors.lampRed,
        lightOff = HardwareColors.beigeShade,
        shadow = Palette.tealLight,
        top = TelevisionTop.Handle,
        stand = TelevisionStand.Joined,
        tip = TipMotion.Swivel,
        chin = TelevisionChin.Sockets,
      ),
    deck =
      DeckSkin(
        face = HardwareColors.beige,
        bevel = HardwareColors.beigeShade,
        wellFrame = HardwareColors.shellOutline,
        cover = WellCover.Flap,
        displayGround = HardwareColors.displayGround,
        displayGlow = HardwareColors.displayGlow,
        keys = PillKeys,
        print = Palette.mutedOnPaper,
        lightOn = Palette.tealLight,
        lightOff = HardwareColors.silverShade,
      ),
    remote =
      RemoteSkin(
        body = HardwareColors.beige,
        outline = HardwareColors.shellOutline,
        detail = HardwareColors.silverShade,
        print = Palette.mutedOnPaper,
        label = HardwareColors.shell,
        led = HardwareColors.lampRed,
        displayGround = HardwareColors.displayGround,
        displayGlow = HardwareColors.displayGlow,
        keys = PillKeys,
        stepKeys = PillKeys.with(cap = Palette.tealLight, capPressed = Palette.teal),
        speedKeys = PillKeys.with(cap = Palette.yellow, capPressed = HardwareColors.beigeShade),
        resetKeys = PillKeys.with(cap = Palette.magenta, ink = Palette.white, capPressed = Palette.magentaDeep),
        meterOn = Palette.teal,
        meterOff = HardwareColors.beigeShade,
        shape = RoundedCornerShape(30.dp),
      ),
  )

private val CameraKeys =
  KeySkin(
    cap = HardwareColors.shellEmboss,
    capPressed = HardwareColors.shellRaised,
    lip = HardwareColors.shellOutline,
    outline = HardwareColors.shellOutline,
    ink = HardwareColors.hub,
    inkOff = HardwareColors.shellDetail,
    lightOn = Palette.yellow,
    lightOff = HardwareColors.shellRaised,
  )

/** Flat keys that travel half as far as a deck's. */
private val CamcorderRemoteKeys =
  KeySkin(
    cap = HardwareColors.shellEmboss,
    capPressed = HardwareColors.shellDetail,
    lip = HardwareColors.shellOutline,
    outline = HardwareColors.shellOutline,
    ink = HardwareColors.hub,
    inkOff = HardwareColors.shellDetail,
    lightOn = Palette.yellow,
    lightOff = HardwareColors.shellRaised,
    shape = KeyShape.Square,
    travel = 0.5f,
  )

private val CamcorderSet =
  HardwareSet(
    television =
      TelevisionSkin(
        body = HardwareColors.shellRaised,
        detail = HardwareColors.slot,
        print = HardwareColors.panelPrint,
        lightOn = HardwareColors.lampRed,
        lightOff = HardwareColors.shellDetail,
        top = TelevisionTop.None,
        stand = TelevisionStand.Hinge,
        tube = TubeShape.Flat,
        viewfinder = true,
        shape = RoundedCornerShape(14.dp),
        tip = TipMotion.Twist,
      ),
    deck =
      DeckSkin(
        face = HardwareColors.shellDetail,
        bevel = HardwareColors.shellEmboss,
        wellFrame = HardwareColors.shellRaised,
        cover = WellCover.Door,
        displayGround = HardwareColors.oliveDisplayGround,
        displayGlow = HardwareColors.oliveDisplay,
        keys = CameraKeys,
        print = HardwareColors.panelPrint,
        lightOn = Palette.yellow,
        lightOff = HardwareColors.shellRaised,
        strip = DeckStrip.Camera,
        feet = false,
        // A camera body: rounder than a deck, and rounder still at the front of the top.
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 24.dp, bottomEnd = 18.dp, bottomStart = 18.dp),
      ),
    remote =
      RemoteSkin(
        body = HardwareColors.shellRaised,
        outline = HardwareColors.shellOutline,
        detail = HardwareColors.shellEmboss,
        print = HardwareColors.panelPrint,
        label = HardwareColors.hub,
        led = HardwareColors.lampRed,
        displayGround = HardwareColors.oliveDisplayGround,
        displayGlow = HardwareColors.oliveDisplay,
        keys = CamcorderRemoteKeys,
        resetKeys =
          CamcorderRemoteKeys.with(
            cap = Palette.yellow,
            ink = HardwareColors.shellOutline,
            capPressed = Palette.yellow,
          ),
        meterOn = Palette.yellow,
        meterOff = HardwareColors.shellEmboss,
        shape = RoundedCornerShape(8.dp),
        stampKey = true,
      ),
  )

private val StudioKeys =
  KeySkin(
    cap = HardwareColors.creamKey,
    capPressed = HardwareColors.amberDisplay,
    lip = HardwareColors.shellOutline,
    outline = HardwareColors.shellOutline,
    ink = HardwareColors.shell,
    inkOff = HardwareColors.silverShade,
    lightOn = HardwareColors.shellOutline,
    lightOff = HardwareColors.studioPanel,
    shape = KeyShape.Square,
    // A pressed key lights orange, which a dead key must not.
    capDead = HardwareColors.silverShade,
  )

private val EditBaySet =
  HardwareSet(
    television =
      TelevisionSkin(
        body = HardwareColors.rackMonitor,
        detail = HardwareColors.shellOutline,
        print = HardwareColors.shellOutline,
        lightOn = HardwareColors.displayGlow,
        lightOff = HardwareColors.silverShade,
        top = TelevisionTop.Tally,
        stand = TelevisionStand.Screws,
        chin = TelevisionChin.Knobs,
        tube = TubeShape.Monitor,
        shape = RoundedCornerShape(6.dp),
        tip = TipMotion.Ratchet,
        lampOn = HardwareColors.lampRed,
        lampOff = HardwareColors.lampDim,
      ),
    deck =
      DeckSkin(
        face = HardwareColors.studioPanel,
        bevel = HardwareColors.silverShade,
        wellFrame = HardwareColors.shellOutline,
        cover = WellCover.Shutter,
        displayGround = HardwareColors.amberDisplayGround,
        displayGlow = HardwareColors.amberDisplay,
        keys = StudioKeys,
        // Play lights teal when it is down, and the other keys orange.
        playKeys = StudioKeys.with(capPressed = HardwareColors.displayGlow),
        print = HardwareColors.shell,
        lightOn = HardwareColors.displayGlow,
        lightOff = HardwareColors.silverShade,
        counter = CounterStyle.Timecode,
        strip = DeckStrip.Meters,
        ears = true,
        jogWheel = true,
        shape = RoundedCornerShape(6.dp),
      ),
    remote =
      RemoteSkin(
        body = HardwareColors.studioPanel,
        outline = HardwareColors.shellOutline,
        detail = HardwareColors.silverShade,
        print = HardwareColors.shell,
        label = HardwareColors.shell,
        led = HardwareColors.lampRed,
        displayGround = HardwareColors.amberDisplayGround,
        displayGlow = HardwareColors.amberDisplay,
        keys = StudioKeys,
        speedKeys = StudioKeys.with(capPressed = HardwareColors.displayGlow),
        resetKeys = StudioKeys.with(cap = HardwareColors.amberDisplay),
        meterOn = HardwareColors.displayGlow,
        meterOff = HardwareColors.silverShade,
        tallMeter = true,
        wearFader = true,
        shape = RoundedCornerShape(4.dp),
      ),
  )
