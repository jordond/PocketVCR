package app.bekindrewind.core.platform.background

import platform.BackgroundTasks.BGContinuedProcessingTaskRequestResourcesDefault
import platform.BackgroundTasks.BGContinuedProcessingTaskRequestResourcesGPU
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ContinuedProcessingPolicyTest {
  @Test
  fun shouldRequest_ios26WithGpu_requests() {
    assertTrue(shouldRequestContinuedProcessing(26, BGContinuedProcessingTaskRequestResourcesGPU))
  }

  @Test
  fun shouldRequest_laterIosWithGpu_requests() {
    assertTrue(shouldRequestContinuedProcessing(27, BGContinuedProcessingTaskRequestResourcesGPU))
  }

  @Test
  fun shouldRequest_ios25WithGpu_doesNotRequest() {
    assertFalse(shouldRequestContinuedProcessing(25, BGContinuedProcessingTaskRequestResourcesGPU))
  }

  @Test
  fun shouldRequest_ios26WithoutGpu_doesNotRequest() {
    assertFalse(shouldRequestContinuedProcessing(26, BGContinuedProcessingTaskRequestResourcesDefault))
  }
}
