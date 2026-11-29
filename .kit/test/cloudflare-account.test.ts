import { describe, expect, test } from 'bun:test'
import { ExitCode, KitError } from '@jordond/kit'
import { cloudflareAccount, dotenvAccountId, remoteCommand } from '../commands/_lib/cloudflare-account'

const Account = 'a-test-account-id'
const Other = 'another-test-account-id'
const words = (line: string) => line.split(' ')
const inShell = (id: string) => ({ CLOUDFLARE_ACCOUNT_ID: id })
const inFile = (id: string) => `OTHER=1\nCLOUDFLARE_ACCOUNT_ID=${id}\n`

function refusal(argv: string, env: Record<string, string | undefined>, dotenv?: string): KitError {
  try {
    cloudflareAccount(words(argv), env, dotenv)
  } catch (err) {
    if (err instanceof KitError) return err
    throw err
  }
  throw new Error(`expected ${argv} to be refused`)
}

describe('remoteCommand', () => {
  test('names every command that reaches the account', () => {
    expect(remoteCommand(words('deploy api'))).toBe('kit deploy')
    expect(remoteCommand(words('deploy api --preview'))).toBe('kit deploy')
    expect(remoteCommand(words('release rollback api'))).toBe('kit release rollback')
    expect(remoteCommand(words('release rollback api --dry-run'))).toBe('kit release rollback')
    expect(remoteCommand(words('logs api'))).toBe('kit logs')
    expect(remoteCommand(words('db migrate --remote'))).toBe('kit db migrate --remote')
    expect(remoteCommand(words('db migrate --db analytics --remote'))).toBe('kit db migrate --remote')
    expect(remoteCommand(words('config set @display.json --remote --dry-run'))).toBe('kit config set --remote')
  })

  test('takes every kit wrangler as remote, whatever it runs', () => {
    expect(remoteCommand(words('wrangler api deploy'))).toBe('kit wrangler')
    expect(remoteCommand(words('wrangler admin secret put CF_ACCESS_TEAM_DOMAIN'))).toBe('kit wrangler')
    expect(remoteCommand(words('wrangler api tail'))).toBe('kit wrangler')
    expect(remoteCommand(words('wrangler api versions list'))).toBe('kit wrangler')
  })

  test('takes env push as remote unless it pushes the repository’s secrets alone', () => {
    expect(remoteCommand(words('env push'))).toBe('kit env push')
    expect(remoteCommand(words('env push --workers'))).toBe('kit env push')
    expect(remoteCommand(words('env push --all'))).toBe('kit env push')
    expect(remoteCommand(words('env push --target admin --github'))).toBe('kit env push')
    expect(remoteCommand(words('env push -t admin --github'))).toBe('kit env push')
    expect(remoteCommand(words('env push --github --workers'))).toBe('kit env push')
    expect(remoteCommand(words('env push --github'))).toBeUndefined()
  })

  test('takes env rotate as remote when it pushes', () => {
    expect(remoteCommand(words('env rotate INTERNAL_API_SECRET --push'))).toBe('kit env rotate --push')
    expect(remoteCommand(words('env rotate INTERNAL_API_SECRET'))).toBeUndefined()
  })

  test('reads --remote after -- too', () => {
    expect(remoteCommand(words('dev api -- --remote'))).toBe('kit dev api --remote')
    expect(remoteCommand(words('test api -- --remote'))).toBe('kit test api --remote')
  })

  test('leaves the local commands alone', () => {
    expect(remoteCommand([])).toBeUndefined()
    expect(remoteCommand(words('dev api'))).toBeUndefined()
    expect(remoteCommand(words('test api shared admin'))).toBeUndefined()
    expect(remoteCommand(words('build api'))).toBeUndefined()
    expect(remoteCommand(words('db migrate'))).toBeUndefined()
    expect(remoteCommand(words('config get'))).toBeUndefined()
    expect(remoteCommand(words('env sync'))).toBeUndefined()
    expect(remoteCommand(words('deploy api --dry-run'))).toBeUndefined()
  })

  test('leaves the store releases and the local database commands alone', () => {
    for (const line of ['release ios', 'release android', 'release status', 'release promote', 'release rollout']) {
      expect(remoteCommand(words(line))).toBeUndefined()
    }
    for (const sub of ['list', 'create', 'exec', 'backup', 'restore', 'seed', 'reset']) {
      expect(remoteCommand(words(`db ${sub}`))).toBeUndefined()
      expect(remoteCommand(words(`db ${sub} --remote`))).toBe(`kit db ${sub} --remote`)
    }
    expect(remoteCommand(words('open api'))).toBeUndefined()
  })
})

describe('dotenvAccountId', () => {
  test('reads the first line that sets it, as kit reads .env', () => {
    expect(dotenvAccountId(inFile(Account))).toBe(Account)
    expect(dotenvAccountId(`export CLOUDFLARE_ACCOUNT_ID="${Account}" # ours\nCLOUDFLARE_ACCOUNT_ID=${Other}`)).toBe(
      Account,
    )
    expect(dotenvAccountId(`CLOUDFLARE_ACCOUNT_ID='${Account}'`)).toBe(Account)
    expect(dotenvAccountId(`CLOUDFLARE_ACCOUNT_ID=${Account} # ours`)).toBe(Account)
  })

  test('is undefined for a blank value, a comment, or no line at all', () => {
    expect(dotenvAccountId('CLOUDFLARE_ACCOUNT_ID=\n')).toBeUndefined()
    expect(dotenvAccountId('CLOUDFLARE_ACCOUNT_ID=  # later')).toBeUndefined()
    expect(dotenvAccountId(`# CLOUDFLARE_ACCOUNT_ID=${Account}`)).toBeUndefined()
    expect(dotenvAccountId('OTHER=1')).toBeUndefined()
  })
})

describe('cloudflareAccount', () => {
  test('refuses a remote command with no account id, before anything runs, naming the variable', () => {
    for (const env of [{}, inShell(''), inShell('  ')]) {
      const err = refusal('deploy api', env, 'CLOUDFLARE_ACCOUNT_ID=\n')
      expect(err.exitCode).toBe(ExitCode.config)
      expect(err.message).toBe('kit deploy reaches the Cloudflare account, and CLOUDFLARE_ACCOUNT_ID is not set')
      expect(err.hint).toContain('.env')
    }
    expect(refusal('db migrate --remote', {}).message).toContain('kit db migrate --remote')
    expect(refusal('config set @display.json --remote', {}).message).toContain('kit config set --remote')
    expect(refusal('env push --target admin --github', {}).message).toContain('kit env push')
    expect(refusal('wrangler api deploy', {}).message).toContain('kit wrangler')
    expect(refusal('env rotate INTERNAL_API_SECRET --push', {}).message).toContain('kit env rotate --push')
    expect(refusal('dev api -- --remote', {}).message).toContain('--remote')
  })

  test('refuses a remote command when the shell and .env name different accounts, naming neither id', () => {
    const err = refusal('deploy api', inShell(Other), inFile(Account))
    expect(err.exitCode).toBe(ExitCode.config)
    expect(err.message).toBe(
      'kit deploy reaches the Cloudflare account, and CLOUDFLARE_ACCOUNT_ID in the shell differs from the one in .env',
    )
    expect(`${err.message} ${err.hint}`).not.toContain(Account)
    expect(`${err.message} ${err.hint}`).not.toContain(Other)
  })

  test('gives a remote command the one id there is, trimmed, from .env or from the environment alone', () => {
    expect(cloudflareAccount(words('deploy api'), {}, inFile(Account))).toBe(Account)
    expect(cloudflareAccount(words('deploy api'), inShell(Account), inFile(Account))).toBe(Account)
    expect(cloudflareAccount(words('deploy api'), inShell(` ${Account} `), undefined)).toBe(Account)
    expect(cloudflareAccount(words('deploy api'), inShell(Account), 'OTHER=1\n')).toBe(Account)
  })

  test('never refuses a command asked for its help', () => {
    expect(cloudflareAccount(words('deploy api --help'), {}, undefined)).toBeUndefined()
    expect(cloudflareAccount(words('db migrate --remote -h'), {}, undefined)).toBeUndefined()
    expect(cloudflareAccount(words('deploy api --help'), inShell(Other), inFile(Account))).toBeUndefined()
  })

  test('runs a local command without an id, or with two that disagree, and pins none then', () => {
    expect(cloudflareAccount(words('dev api'), {}, undefined)).toBeUndefined()
    expect(cloudflareAccount(words('db migrate'), {}, undefined)).toBeUndefined()
    expect(cloudflareAccount(words('test api'), inShell(Other), inFile(Account))).toBeUndefined()
    expect(cloudflareAccount(words('test api'), {}, inFile(Account))).toBe(Account)
  })
})
