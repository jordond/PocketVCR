package com.pocketvcr.core.platform.export

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.pocketvcr.core.platform.share.instagramStories
import io.github.vinceglb.filekit.dialogs.compose.rememberShareFileLauncher

private val Offered = listOf(SaveDestination.Gallery, SaveDestination.File, SaveDestination.Share)

// The story sits after the gallery, where the screen gives it its own button.
private val OfferedWithStory =
  listOf(SaveDestination.Gallery, SaveDestination.Story, SaveDestination.File, SaveDestination.Share)

@Composable
internal actual fun rememberExportDestination(onResult: (SaveDestination, SaveOutcome) -> Unit): ExportDestination {
  val result by rememberUpdatedState(onResult)
  val launcher = rememberShareFileLauncher(onError = { result(SaveDestination.Share, SaveOutcome.Failed(it.message)) })
  val stories = remember { instagramStories() }
  // Asked once: a story is offered only where Instagram would take it, so no one is sent to a refusal.
  val offered = remember(stories) { if (stories.isAvailable()) OfferedWithStory else Offered }
  return rememberFileExportDestination(
    offered = offered,
    share = remember(launcher) { launcher::launch },
    onResult = onResult,
    story = remember(stories) { stories::share },
  )
}
