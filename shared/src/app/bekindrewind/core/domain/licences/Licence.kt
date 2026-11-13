package app.bekindrewind.core.domain.licences

import androidx.compose.runtime.Immutable
import kotlin.jvm.JvmInline

@JvmInline
value class LicenceId(
  val value: String,
)

/** Something the app is built from, such as a font, and the licence it comes under. */
@Immutable
data class Licence(
  val id: LicenceId,
  val name: String,
  val licenceName: String,
)

interface LicenceRepository {
  suspend fun list(): List<Licence>

  /** The full text of the licence, or null when there is none for [id]. */
  suspend fun text(id: LicenceId): String?
}
