package com.pocketvcr.core.data.config

import com.pocketvcr.core.model.app.ServerAddress
import kotlinx.coroutines.flow.Flow

/**
 * Asks production unless a development build was pointed elsewhere.
 */
internal interface ApiServer {
  /**
   * Gives false in a release build, which always asks production.
   */
  val available: Boolean

  /**
   * Gives the address a development build chose, or null for production.
   */
  val chosen: Flow<ServerAddress?>

  suspend fun address(): ServerAddress

  /**
   * Points a development build at [address], or back at production for null. A release build ignores it.
   */
  suspend fun choose(address: ServerAddress?)
}
