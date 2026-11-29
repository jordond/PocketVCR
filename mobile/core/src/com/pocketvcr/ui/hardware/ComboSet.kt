package com.pocketvcr.ui.hardware

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.pocketvcr.designsystem.theme.Palette
import com.pocketvcr.ui.hardware.television.TipMotion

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

internal val ComboSet =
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
