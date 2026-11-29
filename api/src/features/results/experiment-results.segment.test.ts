// Tests the matcher of an experiment's segment over the shapes RevenueCat might
// give a custom attribute.
import { describe, expect, test } from 'vitest'
import { matchExperimentSegment } from './experiment-results.segment'

const option = (id: string, displayName = id) => ({ id, displayName })
const builtIn = [option('country', 'Country'), option('store', 'Store'), option('product_identifier', 'Product')]

describe('matchExperimentSegment', () => {
  test.each([
    ['the id as the attribute', option('exp_flyer', 'Flyer test')],
    ['the id in another case', option('EXP_FLYER')],
    ['the display name as the attribute', option('ca_123', 'exp_flyer')],
    ['the display name with a note', option('ca_123', 'exp_flyer (Custom attribute)')],
    ['an id namespaced with a colon', option('custom_attribute:exp_flyer', 'Custom attribute')],
    ['an id namespaced with a dot', option('attributes.exp_flyer', 'Custom attribute')],
    ['an id namespaced with a slash and wrapped', option('attributes/$exp_flyer', 'Custom attribute')],
    ['a display name namespaced', option('ca_123', 'Attribute: exp_flyer')],
  ])('finds %s', (_, segment) => {
    expect(matchExperimentSegment([...builtIn, segment], 'flyer')).toEqual(segment)
  })

  test('prefers an id that is the attribute over a name that is', () => {
    const exact = option('exp_flyer', 'Something')
    expect(matchExperimentSegment([option('x', 'exp_flyer'), exact], 'flyer')).toEqual(exact)
  })

  test.each([
    ['nothing but the built-in segments', builtIn],
    ['an attribute of another experiment', [option('exp_flyer2'), option('exp_flyer_after_tap')]],
    ['the key with another prefix', [option('xexp_flyer'), option('flyer'), option('custom_attribute:flyer')]],
    ['no segments at all', []],
  ])('finds none in %s', (_, options) => {
    expect(matchExperimentSegment(options, 'flyer')).toBeNull()
  })
})
