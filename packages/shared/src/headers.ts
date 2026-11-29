import type { ConfigFacts } from './conditions'

/**
 * The facts the app sends with a request, one header each. All are asserted by the client and none
 * is stored: the device re-checks everything that matters before it shows an offer, so a false
 * claim gains nothing.
 */
export const RequestHeader = {
  /**
   * The random install id. The only identity there is: no accounts.
   */
  Install: 'X-PVCR-Install',
  Platform: 'X-PVCR-Platform',
  /**
   * The app's version name, such as `1.2.0`.
   */
  Version: 'X-PVCR-Version',
  Build: 'X-PVCR-Build',
  /**
   * The device's locale, such as `en-CA`.
   */
  Locale: 'X-PVCR-Locale',
  /**
   * Whether the install holds a membership: `true` or `false`.
   */
  Member: 'X-PVCR-Member',
} as const

export type RequestHeader = (typeof RequestHeader)[keyof typeof RequestHeader]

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
