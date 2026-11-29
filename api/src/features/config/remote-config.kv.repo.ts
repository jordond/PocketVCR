import {
  DefaultStoredRemoteConfig,
  readStoredRemoteConfig,
  RemoteConfigKey,
  type StoredMetadata,
  type StoredRemoteConfig,
} from '@pocketvcr/shared'
import { parseJsonOr } from '../../lib/json'
import { logFailure } from '../../lib/log'

/**
 * Document that KV serves, with the history row it came from. `metadata` is null
 * when none was published.
 */
export type StoredSnapshot = { config: StoredRemoteConfig; metadata: StoredMetadata | null }

const isMetadata = (value: unknown): value is StoredMetadata =>
  typeof value === 'object' &&
  value !== null &&
  typeof (value as StoredMetadata).version === 'number' &&
  typeof (value as StoredMetadata).publishedAt === 'number'

/**
 * Stores the latest document in KV `CONFIG` under `RemoteConfigKey`, with `StoredMetadata`
 * beside it. KV is the serving copy only. The history in D1 is the source of truth, and a
 * publish writes it first.
 */
export class KvRemoteConfigRepo {
  constructor(private readonly kv: KVNamespace) {}

  /**
   * Never throws. Returns the default for an absent key, a value that is not JSON, a value that is
   * not a document, or a failed read, so the app always gets an answer. Logs a failed read.
   */
  async read(): Promise<StoredSnapshot> {
    try {
      const { value, metadata } = await this.kv.getWithMetadata<StoredMetadata>(RemoteConfigKey, 'text')
      if (value === null) return { config: DefaultStoredRemoteConfig, metadata: null }
      const parsed = parseJsonOr(value, undefined)
      // A value that is not a document serves the default, which is no published version: its
      // metadata would date and number a document the app is not given.
      if (typeof parsed !== 'object' || parsed === null || Array.isArray(parsed)) {
        return { config: DefaultStoredRemoteConfig, metadata: null }
      }
      return { config: readStoredRemoteConfig(parsed), metadata: isMetadata(metadata) ? metadata : null }
    } catch (err) {
      logFailure('error', 'remote config read failed', err)
      return { config: DefaultStoredRemoteConfig, metadata: null }
    }
  }

  /**
   * Replaces the stored document. The caller has already checked it for
   * publishing. This only writes.
   */
  async put(config: unknown, metadata: StoredMetadata): Promise<void> {
    await this.kv.put(RemoteConfigKey, JSON.stringify(config), { metadata })
  }
}
