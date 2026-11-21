import {
  DefaultStoredRemoteConfig,
  readStoredRemoteConfig,
  RemoteConfigKey,
  type StoredMetadata,
  type StoredRemoteConfig,
} from '@pocketvcr/shared'

/** The document KV serves, with the history row it came from. `metadata` is null when none was published. */
export type StoredSnapshot = { config: StoredRemoteConfig; metadata: StoredMetadata | null }

const isMetadata = (value: unknown): value is StoredMetadata =>
  typeof value === 'object' &&
  value !== null &&
  typeof (value as StoredMetadata).version === 'number' &&
  typeof (value as StoredMetadata).publishedAt === 'number'

/**
 * The latest stored document, in KV `CONFIG` under [RemoteConfigKey], with [StoredMetadata] beside
 * it. KV is the serving copy only: the history in D1 is the truth, and a publish writes it first.
 */
export class KvRemoteConfigRepo {
  constructor(private readonly kv: KVNamespace) {}

  /**
   * Never throws: an absent key, a value that is not JSON, one that is not a document, or a failed
   * read gives the default, so the app is always answered. A failed read is logged.
   */
  async read(): Promise<StoredSnapshot> {
    try {
      const { value, metadata } = await this.kv.getWithMetadata<StoredMetadata>(RemoteConfigKey, 'text')
      if (value === null) return { config: DefaultStoredRemoteConfig, metadata: null }
      const parsed = parseJson(value)
      // A value that is not a document serves the default, which is no published version: its
      // metadata would date and number a document the app is not given.
      if (typeof parsed !== 'object' || parsed === null || Array.isArray(parsed)) {
        return { config: DefaultStoredRemoteConfig, metadata: null }
      }
      return { config: readStoredRemoteConfig(parsed), metadata: isMetadata(metadata) ? metadata : null }
    } catch (err) {
      console.error({ message: 'remote config read failed', error: err instanceof Error ? err.message : String(err) })
      return { config: DefaultStoredRemoteConfig, metadata: null }
    }
  }

  /** Replaces the stored document. The caller has checked it for publishing; this is only the write. */
  async put(config: StoredRemoteConfig, metadata: StoredMetadata): Promise<void> {
    await this.kv.put(RemoteConfigKey, JSON.stringify(config), { metadata })
  }
}

/** [text] as JSON, or undefined when it is not JSON. */
function parseJson(text: string): unknown {
  try {
    return JSON.parse(text) as unknown
  } catch {
    return undefined
  }
}
