// The Cloudflare account comes from `CLOUDFLARE_ACCOUNT_ID`, never from a committed file: no
// wrangler config names an `account_id`, and wrangler reads the variable itself. kit.config.ts
// resolves it on every kit run, from the repo's `.env` and the environment:
//
// - `.env` alone, or the environment alone (CI has no `.env`), gives the id.
// - Both, with the same id, give it. Both, with different ids, refuse a command that reaches the
//   account: a variable exported in the shell for another project never picks this one's account.
//
// A command that reaches the account stops before wrangler runs when there is no id, so it never
// falls back to whichever account a login happens to see. The commands it covers are the ones
// `remoteCommand` names. `--help` on any of them runs on without an id.
import { ExitCode, KitError } from '@jordond/kit'

export const AccountVariable = 'CLOUDFLARE_ACCOUNT_ID'

const ALWAYS_REMOTE = new Set(['deploy', 'logs', 'wrangler'])
const PUSHES_WORKER_SECRETS = ['--target', '-t', '--workers', '--all']

/**
 * The command in `argv` (kit's arguments, without `bun` and the script) that reaches the Cloudflare
 * account, as `kit deploy` or `kit db migrate --remote`, or undefined for one that stays local.
 *
 * - `--remote` anywhere, after `--` included, makes a command remote.
 * - `kit deploy`, `kit logs` and `kit wrangler` (a raw escape hatch to wrangler) always are,
 *   except `kit deploy --dry-run`, which only prints its plan.
 * - `kit release rollback`, a Worker's `wrangler rollback`, always is, `--dry-run` included, since it
 *   lists the deployments first. The other `kit release` commands reach the stores, not Cloudflare.
 * - `kit env push` is, unless `--github` is given and none of `--target`, `-t`, `--workers` and
 *   `--all`, which also push Worker secrets.
 * - `kit env rotate --push` is.
 */
export function remoteCommand(argv: readonly string[]): string | undefined {
  const end = argv.indexOf('--')
  const own = end === -1 ? argv : argv.slice(0, end)
  const words = own.filter((arg) => !arg.startsWith('-'))
  const [command, sub] = words
  if (argv.includes('--remote')) return ['kit', ...words.slice(0, 2), '--remote'].join(' ')
  if (command === undefined) return undefined
  if (command === 'deploy') return own.includes('--dry-run') ? undefined : 'kit deploy'
  if (ALWAYS_REMOTE.has(command)) return `kit ${command}`
  if (command === 'release' && sub === 'rollback') return 'kit release rollback'
  if (command === 'env' && sub === 'push') {
    const githubOnly = own.includes('--github') && !PUSHES_WORKER_SECRETS.some((flag) => own.includes(flag))
    return githubOnly ? undefined : 'kit env push'
  }
  if (command === 'env' && sub === 'rotate' && own.includes('--push')) return 'kit env rotate --push'
  return undefined
}

/**
 * The value of `CLOUDFLARE_ACCOUNT_ID` in the dotenv `text`, read as kit reads `.env`: the first
 * line that sets it, quotes and a trailing comment removed. Undefined when no line sets it, or the
 * value is blank.
 */
export function dotenvAccountId(text: string): string | undefined {
  for (const line of text.split('\n')) {
    const match = /^\s*(?:export\s+)?CLOUDFLARE_ACCOUNT_ID\s*=\s*(.*?)\s*$/.exec(line)
    if (match === null) continue
    const raw = match[1] ?? ''
    const quoted = /^(['"`])(.*?)\1\s*(?:#.*)?$/.exec(raw)
    const value = (quoted ? (quoted[2] ?? '') : raw.startsWith('#') ? '' : raw.replace(/\s+#.*$/, '')).trim()
    return value === '' ? undefined : value
  }
  return undefined
}

/**
 * The account id for kit to pin, for `cloudflare.accountId` in kit.config.ts, from `env` (the
 * process environment, which kit has already filled from `.env` where the shell left a key unset)
 * and `dotenv` (the text of the repo's `.env`, undefined when there is none).
 *
 * For a command that reaches the account ({@link remoteCommand}) it throws a {@link KitError} when
 * there is no id, or when the shell and `.env` name different ones. The message names the sources,
 * never the values. A local command, or one asked for `--help`, never throws: it gets the id, or
 * undefined when there is none or the two disagree.
 */
export function cloudflareAccount(
  argv: readonly string[],
  env: Readonly<Record<string, string | undefined>>,
  dotenv: string | undefined,
): string | undefined {
  const fromEnv = blankToUndefined(env[AccountVariable])
  const fromFile = dotenv === undefined ? undefined : dotenvAccountId(dotenv)
  const command = argv.includes('--help') || argv.includes('-h') ? undefined : remoteCommand(argv)
  if (fromEnv !== undefined && fromFile !== undefined && fromEnv !== fromFile) {
    if (command === undefined) return undefined
    throw new KitError(
      `${command} reaches the Cloudflare account, and ${AccountVariable} in the shell differs from the one in .env`,
      `Unset it in the shell (unset ${AccountVariable}), or make .env and the shell agree`,
      ExitCode.config,
    )
  }
  const id = fromFile ?? fromEnv
  if (id === undefined && command !== undefined) refuseWithoutAccount(command)
  return id
}

export function accountId(env: Readonly<Record<string, string | undefined>>): string | undefined {
  return blankToUndefined(env[AccountVariable])
}

export function refuseWithoutAccount(command: string): never {
  throw new KitError(
    `${command} reaches the Cloudflare account, and ${AccountVariable} is not set`,
    `Put the account id in .env as ${AccountVariable}= (docs/api-deploy.md, "The account"), or export it in the shell`,
    ExitCode.config,
  )
}

function blankToUndefined(value: string | undefined): string | undefined {
  const trimmed = value?.trim()
  return trimmed === undefined || trimmed === '' ? undefined : trimmed
}
