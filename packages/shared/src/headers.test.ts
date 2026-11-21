import { describe, expect, test } from 'vite-plus/test'
import { RequestHeader } from './index'

describe('RequestHeader', () => {
  test('names the six facts the app sends', () => {
    expect(Object.values(RequestHeader)).toEqual([
      'X-PVCR-Install',
      'X-PVCR-Platform',
      'X-PVCR-Version',
      'X-PVCR-Build',
      'X-PVCR-Locale',
      'X-PVCR-Member',
    ])
  })
})
