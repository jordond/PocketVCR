/**
 * The facts the app sends with a request, one header each. All are asserted by the client and none
 * is stored: the device re-checks everything that matters before it shows an offer, so a false
 * claim gains nothing.
 */
export const RequestHeader = {
  /** The random install id. The only identity there is: no accounts. */
  Install: 'X-PVCR-Install',
  /** The platform the app runs on. */
  Platform: 'X-PVCR-Platform',
  /** The app's version name, such as `1.2.0`. */
  Version: 'X-PVCR-Version',
  /** The app's build number. */
  Build: 'X-PVCR-Build',
  /** The device's locale, such as `en-CA`. */
  Locale: 'X-PVCR-Locale',
  /** Whether the install holds a membership: `true` or `false`. */
  Member: 'X-PVCR-Member',
} as const

export type RequestHeader = (typeof RequestHeader)[keyof typeof RequestHeader]
