package com.pocketvcr.core.data.config

import com.pocketvcr.core.model.app.ServerAddress
import kotlinx.coroutines.flow.Flow

/**
 * Asks the address the build was given, unless a development build was pointed elsewhere.
 */
internal interface ApiServer {
  /**
   * Gives false in a release build, which always asks [builtIn].
   */
  val available: Boolean

  /**
   * Gives the address the build was given (`PVCR_API_URL`), or null when it was given none.
   */
  val builtIn: ServerAddress?

  /**
   * Gives the address a development build chose, or null for [builtIn].
   */
  val chosen: Flow<ServerAddress?>

  /**
   * Gives null when there is no server to ask.
   */
  suspend fun address(): ServerAddress?

  /**
   * Points a development build at [address], or back at [builtIn] for null. A release build ignores it.
   */
  suspend fun choose(address: ServerAddress?)
}
