package app.bekindrewind.core.domain.licences

class FakeLicenceRepository(
  private val licences: List<Licence> = emptyList(),
  private val texts: Map<LicenceId, String> = emptyMap(),
) : LicenceRepository {
  override suspend fun list(): List<Licence> = licences

  override suspend fun text(id: LicenceId): String? = texts[id]
}
