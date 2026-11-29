package com.pocketvcr.ui.hardware

internal val RentalKeys =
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

internal val RentalSet =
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
