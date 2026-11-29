package com.pocketvcr.core.domain.config

/**
 * Takes "New" off the shelf's store button for good once a page of the store was opened, from anywhere. Waits for what
 * [ReadDisplay] waits for, so a page opened at launch still counts.
 */
internal interface SeeStore {
  suspend operator fun invoke()
}
