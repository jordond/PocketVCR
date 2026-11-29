// Tests the audit log against the local D1, emptied and migrated before every test
// (src/test/setup.ts).
import { env } from 'cloudflare:workers'
import { describe, expect, test } from 'vitest'
import { seedVersion } from '../../test/history'
import { D1RemoteConfigHistoryRepo } from '../config/remote-config.history.repo'
import { AdminAuditRepo } from './admin-audit.repo'

const author = (note: string | null = null) => ({ actor: 'ops@pocketvcr.com', note, createdAt: 1000 })
const publish = (base: number) => ({ eventType: 'config.publish', base }) as const

describe('a version and its audit row', () => {
  test('land together, the audit row naming the version the batch wrote', async () => {
    const history = new D1RemoteConfigHistoryRepo(env.DB)
    // Writes a row without an audit row first, so the versions and the audit ids differ.
    await seedVersion(env.DB, { schema: 1 }, author())

    const version = await history.appendIfNewest({ schema: 1 }, author('second'), publish(1))

    expect(version).toBe(2)
    expect(await new AdminAuditRepo(env.DB).list(10)).toEqual([
      {
        id: 1,
        at: 1000,
        actor: 'ops@pocketvcr.com',
        eventType: 'config.publish',
        subjectId: 'remote_config',
        data: { version: 2, note: 'second' },
      },
    ])
  })

  test('neither lands when the base is no longer the newest version', async () => {
    const history = new D1RemoteConfigHistoryRepo(env.DB)
    await seedVersion(env.DB, { schema: 1 }, author())
    await seedVersion(env.DB, { schema: 1 }, author())

    expect(await history.appendIfNewest({ schema: 1 }, author('stale'), publish(1))).toBeNull()
    expect(await history.appendIfNewest({ schema: 1 }, author('none'), publish(0))).toBeNull()

    expect((await history.history(10)).map((row) => row.version)).toEqual([2, 1])
    expect(await new AdminAuditRepo(env.DB).list(10)).toEqual([])
  })

  test('neither lands when the audit row cannot be written', async () => {
    const history = new D1RemoteConfigHistoryRepo(env.DB)
    await env.DB.exec('DROP TABLE admin_audit')

    await expect(history.appendIfNewest({ schema: 1 }, author(), publish(0))).rejects.toThrow()

    expect(await history.history(10)).toEqual([])
  })

  test('a version with no actor is audited as admin:unknown', async () => {
    await new D1RemoteConfigHistoryRepo(env.DB).appendIfNewest(
      { schema: 1 },
      { actor: null, note: null, createdAt: 1 },
      { eventType: 'config.rollback', base: 0 },
    )

    expect(await new AdminAuditRepo(env.DB).list(1)).toMatchObject([
      { actor: 'admin:unknown', data: { version: 1, note: null } },
    ])
  })
})

describe('admin_audit', () => {
  test('is append-only: the triggers refuse an UPDATE and a DELETE', async () => {
    await new D1RemoteConfigHistoryRepo(env.DB).appendIfNewest({ schema: 1 }, author(), publish(0))

    await expect(env.DB.prepare("UPDATE admin_audit SET actor = 'someone else'").run()).rejects.toThrow(
      'admin_audit is append-only',
    )
    await expect(env.DB.prepare('DELETE FROM admin_audit').run()).rejects.toThrow('admin_audit is append-only')
    expect(await new AdminAuditRepo(env.DB).list(10)).toHaveLength(1)
  })

  test('lists newest first, up to the limit', async () => {
    const history = new D1RemoteConfigHistoryRepo(env.DB)
    for (const [base, note] of ['a', 'b', 'c'].entries()) {
      await history.appendIfNewest({ schema: 1 }, author(note), publish(base))
    }

    expect((await new AdminAuditRepo(env.DB).list(2)).map((entry) => entry.id)).toEqual([3, 2])
  })
})
