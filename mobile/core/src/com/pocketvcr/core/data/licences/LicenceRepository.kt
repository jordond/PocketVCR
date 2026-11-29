package com.pocketvcr.core.data.licences

import com.pocketvcr.core.model.licences.Licence
import com.pocketvcr.core.model.licences.LicenceId

internal interface LicenceRepository {
  suspend fun list(): List<Licence>

  suspend fun text(id: LicenceId): String?
}
