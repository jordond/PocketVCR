package com.pocketvcr.core.data.licences

import com.pocketvcr.core.model.licences.Licence
import com.pocketvcr.core.model.licences.LicenceId

internal class FakeLicenceRepository(
  private val licences: List<Licence> = emptyList(),
  private val texts: Map<LicenceId, String> = emptyMap(),
) : LicenceRepository {
  override suspend fun list(): List<Licence> = licences

  override suspend fun text(id: LicenceId): String? = texts[id]
}
