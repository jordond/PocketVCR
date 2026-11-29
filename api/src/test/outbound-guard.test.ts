// Tests the guard src/test/setup.ts puts round `fetch`, so no test can reach RevenueCat. A call
// that would is refused and recorded, and fails its test after it ends, even when the code under
// test swallowed the refusal (the reader answers `upstream`).
import { describe, expect, test } from 'vitest'
import { takeBlockedCalls } from './outbound-guard'

describe('the outbound guard', () => {
  test('refuses an unstubbed fetch to RevenueCat and records it', async () => {
    await expect(fetch('https://api.revenuecat.com/v2/projects/proj/charts/revenue')).rejects.toThrow(
      'a test tried to reach RevenueCat',
    )
    await expect(fetch(new Request('https://API.revenuecat.com/v2/x'))).rejects.toThrow()

    // Drained here, so this test's own calls do not fail it.
    expect(takeBlockedCalls()).toEqual([
      'https://api.revenuecat.com/v2/projects/proj/charts/revenue',
      'https://api.revenuecat.com/v2/x',
    ])
  })
})
