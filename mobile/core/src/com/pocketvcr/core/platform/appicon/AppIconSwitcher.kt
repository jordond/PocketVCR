package com.pocketvcr.core.platform.appicon

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.domain.appicon.AppIcon
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

/** The system holds the chosen icon and nothing here stores it, so [current] is always the truth. */
interface AppIconSwitcher {
  /** False where the home-screen icon cannot change, which is desktop and web. */
  val isSupported: Boolean

  /** Some launchers (Samsung's One UI) drop a pinned home-screen shortcut when the icon changes. */
  val mayDropHomeShortcut: Boolean

  suspend fun current(): AppIcon

  /** Android finishes every task that was opened through a launcher alias the switch disables, this app's included. */
  suspend fun closesApp(icon: AppIcon): Boolean

  /**
   * Call it only from a tap: iOS shows its own alert every time, and Android may close the app.
   * False when the icon did not change.
   */
  suspend fun set(icon: AppIcon): Boolean
}

internal expect fun platformAppIconSwitcher(): AppIconSwitcher

@BindingContainer
@ContributesTo(AppScope::class)
internal object AppIconSwitcherModule {
  @Provides
  @SingleIn(AppScope::class)
  fun provideAppIconSwitcher(): AppIconSwitcher = platformAppIconSwitcher()
}

internal object NoAppIconSwitcher : AppIconSwitcher {
  override val isSupported: Boolean = false

  override val mayDropHomeShortcut: Boolean = false

  override suspend fun current(): AppIcon = AppIcon.Default

  override suspend fun closesApp(icon: AppIcon): Boolean = false

  override suspend fun set(icon: AppIcon): Boolean = false
}
