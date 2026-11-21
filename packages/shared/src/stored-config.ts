import type { z } from 'zod'
import { RequestHeader } from './headers'
import { DefaultRemoteConfig, RemoteConfig } from './remote-config'

/**
 * The stored document and how the Worker turns it into what it serves (docs/api.md, "Serving").
 *
 * Stored is not served. The stored document is the served [RemoteConfig] plus what only the server
 * reads: the conditions, overrides and experiments of the epic's milestone 6. Today it has none of
 * them, so [StoredRemoteConfig] reads the served sections as the app does and keeps every other
 * top-level key as it is, for [resolveRemoteConfig] to read once it can. [servedRemoteConfig] parses
 * the resolved document as the served schema, which strips them, so nothing server-only reaches an
 * app.
 */

/** The KV key of the latest stored document, in the `CONFIG` namespace. */
export const RemoteConfigKey = 'remote_config'

/** The D1 table of every published document, append-only (`api/migrations/0001_remote_config.sql`). */
export const RemoteConfigTable = 'remote_config'

/** What KV keeps beside the document: which history row it is and when it was published, in epoch ms. */
export type StoredMetadata = { version: number; publishedAt: number }

/** The stored document: the served sections read leniently, any other top-level key kept. */
export const StoredRemoteConfig = RemoteConfig.loose()
export type StoredRemoteConfig = z.output<typeof StoredRemoteConfig>

/** What an absent or unreadable stored document reads as: the served default, nothing server-only. */
export const DefaultStoredRemoteConfig: StoredRemoteConfig = StoredRemoteConfig.parse(DefaultRemoteConfig)

/**
 * [input] as a stored document, or the default when it is not one (not a JSON object, or absent).
 * The Worker serves what this gives, so a stored document that cannot be read serves the default
 * rather than an error.
 */
export function readStoredRemoteConfig(input: unknown): StoredRemoteConfig {
  if (typeof input !== 'object' || input === null || Array.isArray(input)) return DefaultStoredRemoteConfig
  const result = StoredRemoteConfig.safeParse(input)
  return result.success ? result.data : DefaultStoredRemoteConfig
}

/**
 * What the app says about itself, one header each ([RequestHeader]). All are claims and none is
 * stored; a fact the request did not send is absent. Milestone 6's conditions read them.
 */
export type ConfigFacts = {
  install?: string
  platform?: string
  version?: string
  build?: string
  locale?: string
  member?: boolean
}

/** The facts of a request, from [header], which gives a header's value by name or undefined. */
export function factsFromHeaders(header: (name: string) => string | null | undefined): ConfigFacts {
  const facts: ConfigFacts = {}
  const text = (name: RequestHeader): string | undefined => {
    const value = header(name)?.trim()
    return value === undefined || value === '' ? undefined : value
  }
  const install = text(RequestHeader.Install)
  const platform = text(RequestHeader.Platform)
  const version = text(RequestHeader.Version)
  const build = text(RequestHeader.Build)
  const locale = text(RequestHeader.Locale)
  const member = text(RequestHeader.Member)
  if (install !== undefined) facts.install = install
  if (platform !== undefined) facts.platform = platform
  if (version !== undefined) facts.version = version
  if (build !== undefined) facts.build = build
  if (locale !== undefined) facts.locale = locale
  if (member === 'true') facts.member = true
  if (member === 'false') facts.member = false
  return facts
}

/**
 * The stored document as it applies to a request with [facts]. The identity today: milestone 6
 * applies the condition overrides and the experiment arms here and drops the promos whose
 * conditions did not match, changing only this body.
 */
export function resolveRemoteConfig(stored: StoredRemoteConfig, facts: ConfigFacts): StoredRemoteConfig {
  void facts
  return stored
}

/** What the Worker serves for [stored] to a request with [facts]: resolved, then stripped to the served shape. */
export function servedRemoteConfig(stored: StoredRemoteConfig, facts: ConfigFacts): RemoteConfig {
  return RemoteConfig.parse(resolveRemoteConfig(stored, facts))
}
