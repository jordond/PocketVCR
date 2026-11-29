import { ExitCode, KitError } from '@jordond/kit'

/**
 * The repo root kit found, or a {@link KitError} telling the user to run `command` inside the repo.
 * Every repo command reads or writes files relative to it.
 */
export function requireRoot(ctx: { root: string | undefined }, command: string): string {
  if (ctx.root === undefined) {
    throw new KitError('No kit.config.ts found', `Run \`${command}\` inside the repo`, ExitCode.config)
  }
  return ctx.root
}
