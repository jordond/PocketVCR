import {
  type ConfigFacts,
  type ExperimentReason,
  factsFromHeaders,
  readStoredRemoteConfig,
  RequestHeader,
  type Resolution,
  resolveRemoteConfig,
} from '@pocketvcr/shared'
import type { JsonObject } from './json'

/*
 * The simulator (docs/admin.md, "The simulator"): `resolveRemoteConfig` from `@pocketvcr/shared`, the
 * function the Worker and `kit config simulate` run, over the draft or the published document, here
 * in the browser. Nothing is fetched and nothing is written.
 */

/**
 * The anchor of the simulator on the conditions and experiments screens, for a link from the overview.
 */
export const SimulatorAnchor = 'simulator'

/**
 * What the operator types: each fact as the app would send it in its header, empty for not sent.
 */
export type SimulatorInputs = {
  platform: string
  version: string
  build: string
  /**
   * `true`, `false`, or empty for not sent.
   */
  member: string
  locale: string
  install: string
  /**
   * An instant to judge the time at, or empty for now.
   */
  at: string
}

export const BlankInputs: SimulatorInputs = {
  platform: 'ios',
  version: '',
  build: '',
  member: 'false',
  locale: 'en-CA',
  install: '',
  at: '',
}

/**
 * The facts of `inputs`, read the way the Worker reads a request's headers (`factsFromHeaders`): a
 * blank fact is not sent, and a member that is not `true` or `false` is not sent either.
 */
export function factsOf(inputs: SimulatorInputs): ConfigFacts {
  const headers: Record<string, string> = {
    [RequestHeader.Platform]: inputs.platform,
    [RequestHeader.Version]: inputs.version,
    [RequestHeader.Build]: inputs.build,
    [RequestHeader.Member]: inputs.member,
    [RequestHeader.Locale]: inputs.locale,
    [RequestHeader.Install]: inputs.install,
  }
  return factsFromHeaders((name) => headers[name])
}

/**
 * The time `inputs` judge at: the instant picked, or `now` when none is (or it does not read).
 */
export function timeOf(inputs: SimulatorInputs, now: number): number {
  const at = inputs.at === '' ? Number.NaN : Date.parse(inputs.at)
  return Number.isNaN(at) ? now : at
}

/**
 * What `document` serves an install with `inputs`, read as the Worker reads the stored document.
 */
export function simulate(document: JsonObject, inputs: SimulatorInputs, now: number): Resolution {
  return resolveRemoteConfig(readStoredRemoteConfig(document), factsOf(inputs), timeOf(inputs, now))
}

/**
 * Why an install is in no arm, in the operator's words.
 */
export const ReasonWords: Record<ExperimentReason, string> = {
  in: 'In an arm',
  disabled: 'The experiment is off',
  'no-install': 'No install id was sent',
  audience: 'None of its audience matched',
  'no-arm': 'Its bucket is in no arm',
  repeated: 'An earlier experiment has the same key, and only the first counts',
}

/**
 * How many of a spread of install ids landed where: by variant, and by why not for those in no arm.
 */
export type Spread = { total: number; arms: Record<string, number>; outside: Partial<Record<ExperimentReason, number>> }

export const SpreadDefault = 1000
export const SpreadMax = 100_000

/**
 * `count` install ids from `newId` (random ones by default), each resolved over `document` with the
 * other facts of `inputs`, counted by the arm of the experiment `key` they land in.
 */
export function spread(
  document: JsonObject,
  key: string,
  inputs: SimulatorInputs,
  now: number,
  count: number = SpreadDefault,
  newId: () => string = () => crypto.randomUUID(),
): Spread {
  const stored = readStoredRemoteConfig(document)
  const facts = factsOf({ ...inputs, install: '' })
  const at = timeOf(inputs, now)
  const result: Spread = { total: 0, arms: {}, outside: {} }
  const n = Math.max(0, Math.min(SpreadMax, Math.floor(count)))
  for (let index = 0; index < n; index++) {
    const outcome = resolveRemoteConfig(stored, { ...facts, install: newId() }, at).experiments.find(
      (each) => each.key === key,
    )
    if (outcome === undefined) continue
    result.total++
    if (outcome.variant !== null) result.arms[outcome.variant] = (result.arms[outcome.variant] ?? 0) + 1
    else result.outside[outcome.reason] = (result.outside[outcome.reason] ?? 0) + 1
  }
  return result
}
