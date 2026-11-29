package com.pocketvcr.ui.hardware

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.pocketvcr.ui.hardware.television.TipMotion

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

internal val RecRoomSet =
  HardwareSet(
    television =
      TelevisionSkin(
        body = HardwareColors.cabinetGrain,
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
        displayGround = HardwareColors.shellOutline,
        displayGlow = HardwareColors.hub,
        keys = CreamKeys,
        playKeys = CreamKeys.with(cap = HardwareColors.playOrange, capPressed = HardwareColors.playOrange),
        print = HardwareColors.shell,
        lightOn = HardwareColors.lampRed,
        lightOff = HardwareColors.silverShade,
        counter = CounterStyle.Drums,
        cheeks = HardwareColors.cabinetGrain,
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
        base = HardwareColors.cabinetGrain,
        shape = RoundedCornerShape(8.dp),
      ),
  )
