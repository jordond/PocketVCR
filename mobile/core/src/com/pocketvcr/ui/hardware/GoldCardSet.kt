package com.pocketvcr.ui.hardware

private val GoldKeys =
  KeySkin(
    cap = HardwareColors.goldKey,
    capPressed = HardwareColors.goldFace,
    lip = HardwareColors.goldEdge,
    outline = HardwareColors.shellOutline,
    ink = HardwareColors.goldPrint,
    inkOff = HardwareColors.goldEdge,
    lightOn = HardwareColors.goldGlow,
    lightOff = HardwareColors.goldEdge,
  )

/**
 * Draws the Rental's deck in brushed gold with an amber display, loading from the side. The television and the remote
 * are the Rental's.
 */
internal val GoldCardSet =
  HardwareSet(
    television = RentalSet.television,
    deck =
      DeckSkin(
        face = HardwareColors.goldFace,
        bevel = HardwareColors.goldEdge,
        wellFrame = HardwareColors.goldEdge,
        cover = WellCover.Side,
        displayGround = HardwareColors.goldDisplayGround,
        displayGlow = HardwareColors.goldGlow,
        keys = GoldKeys,
        print = HardwareColors.goldPrint,
        lightOn = HardwareColors.goldGlow,
        lightOff = HardwareColors.goldEdge,
      ),
    remote = RentalSet.remote,
  )
