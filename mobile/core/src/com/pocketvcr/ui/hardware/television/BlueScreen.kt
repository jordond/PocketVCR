package com.pocketvcr.ui.hardware.television

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.pocketvcr.designsystem.preview.PreviewSizes
import com.pocketvcr.designsystem.preview.PreviewTheme
import com.pocketvcr.ui.hardware.HardwareColors

@Composable
internal fun BlueScreen(modifier: Modifier = Modifier) {
  Box(modifier.background(HardwareColors.blueScreen))
}

@Preview(widthDp = PreviewSizes.PhoneSmallWidth)
@Composable
private fun BlueScreenPreview() {
  PreviewTheme(fillWindow = false) { BlueScreen(Modifier.fillMaxWidth().aspectRatio(ScreenAspectRatio)) }
}
