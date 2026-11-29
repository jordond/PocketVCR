package com.pocketvcr.designsystem.preview

import androidx.compose.ui.tooling.preview.Preview

@Preview(name = "Phone", group = "window", widthDp = PreviewSizes.PhoneWidth, heightDp = PreviewSizes.PhoneHeight)
@Preview(name = "Medium", group = "window", widthDp = PreviewSizes.MediumWidth, heightDp = PreviewSizes.MediumHeight)
@Preview(
  name = "Expanded",
  group = "window",
  widthDp = PreviewSizes.ExpandedWidth,
  heightDp = PreviewSizes.ExpandedHeight,
)
internal annotation class WindowPreviews

@Preview(
  name = "Large text",
  widthDp = PreviewSizes.PhoneWidth,
  heightDp = PreviewSizes.PhoneHeight,
  fontScale = PreviewSizes.LargeFontScale,
)
internal annotation class LargeTextPreview
