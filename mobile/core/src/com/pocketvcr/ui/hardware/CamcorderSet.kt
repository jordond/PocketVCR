package com.pocketvcr.ui.hardware

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.pocketvcr.designsystem.theme.Palette
import com.pocketvcr.ui.hardware.television.TipMotion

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

internal val CamcorderSet =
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
