package app.bekindrewind.core.platform.background

import platform.BackgroundTasks.BGContinuedProcessingTaskRequestResourcesGPU

internal const val ContinuedProcessingMajorVersion = 26L

internal fun shouldRequestContinuedProcessing(
  osMajorVersion: Long,
  supportedResources: Long,
): Boolean =
  osMajorVersion >= ContinuedProcessingMajorVersion &&
    supportedResources and BGContinuedProcessingTaskRequestResourcesGPU != 0L
