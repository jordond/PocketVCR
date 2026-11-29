import { describe, expect, test } from 'bun:test'
import { missingBuildValues } from '../preflights/build-config'

describe('missingBuildValues', () => {
  test('names every value a platform needs when none is set', () => {
    expect(missingBuildValues('ios', {})).toEqual(['PVCR_API_URL', 'PVCR_SENTRY_DSN', 'PVCR_REVENUECAT_IOS'])
  })

  test('takes a blank value as missing', () => {
    expect(
      missingBuildValues('android', {
        PVCR_API_URL: 'https://api.example.com',
        PVCR_SENTRY_DSN: ' ',
        PVCR_REVENUECAT_ANDROID: 'goog_x',
      }),
    ).toEqual(['PVCR_SENTRY_DSN'])
  })

  test('needs only its own store key', () => {
    expect(
      missingBuildValues('android', {
        PVCR_API_URL: 'https://api.example.com',
        PVCR_SENTRY_DSN: 'https://dsn.example.com/1',
        PVCR_REVENUECAT_ANDROID: 'goog_x',
      }),
    ).toEqual([])
  })
})
