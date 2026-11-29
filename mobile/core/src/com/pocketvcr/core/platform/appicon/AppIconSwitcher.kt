package com.pocketvcr.core.platform.appicon

import com.pocketvcr.core.di.AppScope
import com.pocketvcr.core.di.IoDispatcher
import com.pocketvcr.core.di.MainDispatcher
import com.pocketvcr.core.model.appicon.AppIcon
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineDispatcher

/**
 * The system holds the chosen icon and nothing here stores it, so [current] is always the truth.
 */
internal interface AppIconSwitcher {
  /**
   * False on desktop and web.
   */
  val isSupported: Boolean

  /**
   * Some launchers (Samsung's One UI) drop a pinned home-screen shortcut when the icon changes.
   */
  val mayDropHomeShortcut: Boolean

  suspend fun current(): AppIcon

  /**
   * Android finishes every task opened through an alias the switch disables, this app's included.
   */
  suspend fun closesApp(icon: AppIcon): Boolean

  /**
   * Call only from a tap: iOS shows its own alert every time, and Android may close the app. False when unchanged.
   */
  suspend fun set(icon: AppIcon): Boolean
}

internal expect fun platformAppIconSwitcher(
  io: CoroutineDispatcher,
  main: CoroutineDispatcher,
): AppIconSwitcher

@BindingContainer
@ContributesTo(AppScope::class)
internal object AppIconSwitcherBindings {
  @Provides
  @SingleIn(AppScope::class)
  fun provideAppIconSwitcher(
    @IoDispatcher io: CoroutineDispatcher,
    @MainDispatcher main: CoroutineDispatcher,
  ): AppIconSwitcher = platformAppIconSwitcher(io, main)
}

internal object NoAppIconSwitcher : AppIconSwitcher {
  override val isSupported: Boolean = false

  override val mayDropHomeShortcut: Boolean = false

  override suspend fun current(): AppIcon = AppIcon.Default

  override suspend fun closesApp(icon: AppIcon): Boolean = false

  override suspend fun set(icon: AppIcon): Boolean = false
}
