package com.pocketvcr.core.domain.appicon

/**
 * Every home-screen icon the app ships, in the order the picker shows them.
 *
 * [id], [androidAlias] and [iosName] are permanent once shipped: both systems remember the
 * chosen icon by its alias or its alternate name across updates, so removing or renaming one
 * leaves an Android upgrader with no launcher entry, and iOS falls back to the primary icon
 * without saying so. [iosName] is null for the primary icon. `AppIconRegistryTest` holds the
 * manifest, the Xcode project and the generated art to this list.
 */
enum class AppIcon(
  val id: String,
  val androidAlias: String,
  val iosName: String?,
) {
  Rental(id = "rental", androidAlias = "IconRental", iosName = null),
  BlankTape(id = "blank_tape", androidAlias = "IconBlankTape", iosName = "AppIcon-BlankTape"),
  Stripes(id = "stripes", androidAlias = "IconStripes", iosName = "AppIcon-Stripes"),
  LateNight(id = "late_night", androidAlias = "IconLateNight", iosName = "AppIcon-LateNight"),
  BlueScreen(id = "blue_screen", androidAlias = "IconBlueScreen", iosName = "AppIcon-BlueScreen"),
  StaffPick(id = "staff_pick", androidAlias = "IconStaffPick", iosName = "AppIcon-StaffPick"),
  ;

  companion object {
    val Default: AppIcon = Rental
  }
}
