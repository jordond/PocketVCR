// No route reads the app's headers or the config yet. This holds the dependency on @pocketvcr/shared
// to what workerd can load, so the first route that does is not also the first to find it broken.
import { DefaultRemoteConfig, RequestHeader, catalog, parseTarget } from '@pocketvcr/shared'
import { expect, test } from 'vitest'

test('@pocketvcr/shared loads inside workerd', () => {
  expect(RequestHeader.Install).toBe('X-PVCR-Install')
})

// The catalog is contract/catalog.json at the repo root, imported from outside the package.
test('the catalog and the config schema load inside workerd', () => {
  expect(catalog.packs).toHaveLength(20)
  expect(parseTarget('pack:Hi8')).toMatchObject({ type: 'pack', pack: { kind: 'formats' } })
  expect(DefaultRemoteConfig.schema).toBe(1)
})
