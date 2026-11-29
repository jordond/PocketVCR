package com.pocketvcr.feature.settings.ui.licences

import com.pocketvcr.core.model.licences.Licence
import com.pocketvcr.core.model.licences.LicenceId

internal fun previewLicences(): List<Licence> =
  listOf(
    Licence(LicenceId("compose"), "Compose Multiplatform", "Apache License 2.0"),
    Licence(LicenceId("filmstrip"), "filmstrip", "Apache License 2.0"),
    Licence(LicenceId("font"), "Space Grotesk", "SIL Open Font License 1.1"),
  )

internal fun previewLicenceParagraphs(): List<String> =
  listOf(
    "Apache License\nVersion 2.0, January 2004",
    "Licensed under the Apache License, Version 2.0 (the \"License\"); you may not use this file except " +
      "in compliance with the License.",
  )
