package com.pocketvcr.core.model.background

/**
 * Tells a stop by the user from one by the system, which is not the user's choice and must not undo anything.
 */
internal enum class StoppedBy {
  User,
  System,
}
