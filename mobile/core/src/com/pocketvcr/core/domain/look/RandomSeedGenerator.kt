package com.pocketvcr.core.domain.look

import com.pocketvcr.core.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlin.random.Random

@ContributesBinding(AppScope::class)
@Inject
internal class RandomSeedGenerator : SeedGenerator {
  override fun next(): Int = Random.nextInt()
}
