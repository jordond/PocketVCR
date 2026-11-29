package com.pocketvcr.core.platform.analytics

/**
 * Each is cleaned to what the server reads ([HeadFields]).
 */
internal data class DeviceFacts(
  /**
   * Only the major part is sent.
   */
  val os: String,
  /**
   * As the platform names it, such as `SM-F966B` or `iPhone17,2`.
   */
  val model: String,
  val form: FormFactor,
)

internal enum class FormFactor(
  val wire: String,
) {
  Phone("phone"),
  Tablet("tablet"),
  Foldable("foldable"),
}
