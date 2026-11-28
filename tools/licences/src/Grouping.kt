package licences

internal data class LibraryGroup(
  val id: LibraryId,
  val name: String,
)

private class GroupRule(
  val groupPrefix: String,
  val artifactPrefix: String?,
  val id: String,
  val name: String,
) {
  fun matches(coordinate: Coordinate): Boolean =
    (coordinate.group == groupPrefix || coordinate.group.startsWith("$groupPrefix.")) &&
      (artifactPrefix == null || coordinate.artifact.startsWith(artifactPrefix))
}

private fun rule(
  groupPrefix: String,
  id: String,
  name: String,
  artifactPrefix: String? = null,
) = GroupRule(groupPrefix, artifactPrefix, id, name)

// The first matching rule wins, so a narrower rule has to come before the broader one.
private val Rules =
  listOf(
    rule("org.jetbrains.compose.hot-reload", "compose-hot-reload", "Compose Hot Reload"),
    rule("org.jetbrains.compose", "compose-multiplatform", "Compose Multiplatform"),
    rule("androidx.compose", "compose-multiplatform", "Compose Multiplatform"),
    rule("androidx.room3", "room", "Room"),
    rule("androidx.sqlite", "androidx-sqlite", "AndroidX SQLite"),
    rule("androidx.lifecycle", "androidx-lifecycle", "AndroidX Lifecycle"),
    rule("org.jetbrains.androidx.lifecycle", "androidx-lifecycle", "AndroidX Lifecycle"),
    rule("androidx.navigation3", "androidx-navigation", "AndroidX Navigation"),
    rule("org.jetbrains.androidx.navigation3", "androidx-navigation", "AndroidX Navigation"),
    rule("androidx.navigationevent", "androidx-navigation", "AndroidX Navigation"),
    rule("org.jetbrains.androidx.navigationevent", "androidx-navigation", "AndroidX Navigation"),
    rule("androidx.savedstate", "androidx-savedstate", "AndroidX SavedState"),
    rule("org.jetbrains.androidx.savedstate", "androidx-savedstate", "AndroidX SavedState"),
    rule("androidx.datastore", "androidx-datastore", "AndroidX DataStore"),
    rule("androidx.annotation", "androidx-annotation", "AndroidX Annotation"),
    rule("androidx.collection", "androidx-collection", "AndroidX Collection"),
    rule("androidx.arch.core", "androidx-arch-core", "AndroidX Arch Core"),
    rule("com.composables", "compose-unstyled", "Compose Unstyled"),
    rule("dev.jordond.filmstrip", "filmstrip", "Filmstrip"),
    rule("dev.jordond.kodio", "kodio", "Kodio"),
    rule("dev.jordond.stateholder", "stateholder", "StateHolder"),
    rule("dev.zacsweers.metro", "metro", "Metro"),
    rule("co.touchlab", "kermit", "Kermit"),
    rule("io.github.vinceglb", "filekit", "FileKit"),
    rule("org.jetbrains.kotlin", "kotlin-stdlib", "Kotlin Standard Library"),
    rule("org.jetbrains.kotlinx", "kotlinx-coroutines", "kotlinx.coroutines", "kotlinx-coroutines"),
    rule("org.jetbrains.kotlinx", "kotlinx-serialization", "kotlinx.serialization", "kotlinx-serialization"),
    rule("org.jetbrains.kotlinx", "kotlinx-io", "kotlinx-io", "kotlinx-io"),
    rule("org.jetbrains.skiko", "skiko", "Skiko"),
    rule("net.java.dev.jna", "jna", "JNA"),
    rule("com.github.hypfvieh", "dbus-java", "dbus-java"),
    rule("com.revenuecat.purchases", "revenuecat-purchases-kmp", "RevenueCat Purchases KMP", "purchases-kmp"),
    rule("com.revenuecat.purchases", "revenuecat-purchases-android", "RevenueCat Purchases for Android"),
    rule("com.google.firebase", "firebase-encoders", "Firebase Encoders", "firebase-encoders"),
    rule("com.google.android.datatransport", "google-datatransport", "Google DataTransport"),
    rule("com.google.android.gms", "google-play-services", "Google Play services"),
    rule("com.google.android.play", "google-play-core", "Google Play Core"),
    rule("com.android.billingclient", "google-play-billing", "Google Play Billing Library"),
  )

internal object Grouping {
  fun of(coordinate: Coordinate): LibraryGroup? =
    Rules.firstOrNull { it.matches(coordinate) }?.let { LibraryGroup(LibraryId(it.id), it.name) }

  fun fallbackId(coordinate: Coordinate): String =
    coordinate.baseArtifact
      .lowercase()
      .replace(Regex("[^a-z0-9]+"), "-")
      .trim('-')
}
