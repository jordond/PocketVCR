package com.pocketvcr.core.data.config

import com.pocketvcr.core.model.app.ServerAddress
import com.pocketvcr.core.model.config.ConfigSync
import com.pocketvcr.core.model.config.RemoteConfig
import kotlinx.coroutines.flow.StateFlow

/**
 * Gives a null [config] until the stored document has been read, so a placement it switches off is
 * not drawn for a frame at launch. Then it gives the stored document, else the default, so no screen
 * waits on the network for the display config.
 */
internal interface RemoteConfigRepository {
  /**
   * Asks for a newer document now and on each return to the front once the last answer is old, and
   * reports the stored document's experiment arms. Only the first call in a run of the app has an
   * effect.
   */
  fun start()

  val config: StateFlow<RemoteConfig?>

  val sync: StateFlow<ConfigSync>

  /**
   * Asks the source for a newer document, and keeps it when one comes. A failure is logged, never
   * thrown. A refresh asked for while one is under way waits for that one and asks nothing more.
   */
  suspend fun refresh()

  /**
   * Points a development build at [address], or back at production for null, and asks it at once. A
   * request under way to the old server is stopped first, so nothing it answers is stored, and the
   * stored tag is dropped, since it was the old server's. A release build ignores it.
   */
  suspend fun useServer(address: ServerAddress?)
}
