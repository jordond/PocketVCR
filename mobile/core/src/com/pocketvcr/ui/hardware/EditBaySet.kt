package com.pocketvcr.ui.hardware

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.pocketvcr.ui.hardware.television.TipMotion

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

internal val EditBaySet =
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
