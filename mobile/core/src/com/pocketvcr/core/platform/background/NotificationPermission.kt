package com.pocketvcr.core.platform.background

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable

/**
 * Asks once. [shouldExplain] is true while the system has a prompt to show that the user has not answered or put off,
 * and the screen says what the prompt is for before [ask] shows it. [skip] puts the prompt off for good.
 */
@Immutable
internal class NotificationPermission(
  val shouldExplain: () -> Boolean,
  val ask: () -> Unit,
  val skip: () -> Unit,
)

/**
 * Runs the latest [onDone] once answered or skipped, or at once with nothing to ask, so a rebuilt screen loses no
 * answer.
 */
@Composable
internal expect fun rememberNotificationPermission(onDone: () -> Unit): NotificationPermission
