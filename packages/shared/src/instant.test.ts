import { describe, expect, test } from 'vite-plus/test'
import { isInstant } from './instant'
import { RemoteConfig } from './remote-config'

describe('isInstant', () => {
  test.each([
    '2026-12-01T00:00:00Z',
    '2028-02-29T23:59:59Z',
    '2026-12-01T00:00:00.123456789Z',
    '2026-12-01T00:00:00.5+05:30',
    '2026-12-01T00:00:00-18:00',
  ])('reads %s', (text) => {
    expect(isInstant(text)).toBe(true)
  })

  test.each([
    'tomorrow',
    '2026-12-01',
    '2026-13-01T00:00:00Z',
    '2026-00-01T00:00:00Z',
    '2026-02-29T00:00:00Z',
    '2026-02-30T00:00:00Z',
    '2026-12-01T24:00:00Z',
    '2026-12-01T00:60:00Z',
    '2026-12-01T00:00:60Z',
    '2026-12-01T00:00:00.1234567891Z',
    '2026-12-01T00:00:00+19:00',
    '2026-12-01T00:00:00+05:60',
  ])('refuses %s', (text) => {
    expect(isInstant(text)).toBe(false)
  })

  // The served reader skips such a promo, as the app does when its Instant.parse throws.
  test('the served reader skips a promo whose instant does not exist and keeps the rest', () => {
    const config = RemoteConfig.parse({
      store: {
        promos: [
          { id: 'bad', target: 'card', from: '2026-13-01T00:00:00Z' },
          { id: 'good', target: 'card', from: '2026-12-01T00:00:00Z' },
        ],
      },
    })

    expect(config.store.promos.map((promo) => promo.id)).toEqual(['good'])
  })
})
