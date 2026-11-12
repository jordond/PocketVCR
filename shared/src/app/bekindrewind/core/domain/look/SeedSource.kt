package app.bekindrewind.core.domain.look

import app.bekindrewind.core.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlin.random.Random

/** Where the noise seed of a new tape's look comes from. */
fun interface SeedSource {
  fun next(): Int
}

@ContributesBinding(AppScope::class)
@Inject
internal class RandomSeedSource : SeedSource {
  override fun next(): Int = Random.nextInt()
}
