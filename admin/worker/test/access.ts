// A Cloudflare Access stand-in for the tests: a team key set of our own, and tokens signed by it.
import { createLocalJWKSet, exportJWK, generateKeyPair, type JWK, SignJWT } from 'jose'
import type { KeysFor } from '../middleware/cf-access'

export const Team = 'pocketvcr-test.cloudflareaccess.com'
export const Audience = 'test-audience-0123456789abcdef'
export const Operator = 'ops@pocketvcr.com'

/** The team's key pair, RS256, with the public half published as a key set. */
const teamKey = await generateKeyPair('RS256', { extractable: true })
const publicJwk: JWK = { ...(await exportJWK(teamKey.publicKey)), kid: 'team', alg: 'RS256' }

/** The team's published keys, for [Team] only. */
export const testKeys: KeysFor = (team) => {
  if (team !== Team) throw new Error(`no keys for ${team}`)
  return createLocalJWKSet({ keys: [publicJwk] })
}

type TokenOptions = {
  audience?: string
  issuer?: string
  email?: string | null
  expiresIn?: string
  key?: CryptoKey
  alg?: string
}

/** A token as Access would sign it for [Operator], with any field changed by [options]. */
export async function token(options: TokenOptions = {}): Promise<string> {
  const { audience = Audience, issuer = `https://${Team}`, email = Operator, expiresIn = '5m' } = options
  return new SignJWT(email === null ? {} : { email })
    .setProtectedHeader({ alg: options.alg ?? 'RS256', kid: 'team' })
    .setAudience(audience)
    .setIssuer(issuer)
    .setIssuedAt()
    .setExpirationTime(expiresIn)
    .sign(options.key ?? teamKey.privateKey)
}

/** A token for [Operator] that expired an hour ago. */
export async function expiredToken(): Promise<string> {
  const now = Math.floor(Date.now() / 1000)
  return new SignJWT({ email: Operator })
    .setProtectedHeader({ alg: 'RS256', kid: 'team' })
    .setAudience(Audience)
    .setIssuer(`https://${Team}`)
    .setIssuedAt(now - 7200)
    .setExpirationTime(now - 3600)
    .sign(teamKey.privateKey)
}

/** A key pair that is not the team's. */
export const strangerKey = (await generateKeyPair('RS256')).privateKey

/** An ES256 key, for a token in an algorithm Access does not use. */
export const ellipticKey = (await generateKeyPair('ES256')).privateKey
