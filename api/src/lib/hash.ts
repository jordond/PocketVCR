export const sha256 = (text: string): Promise<ArrayBuffer> =>
  crypto.subtle.digest('SHA-256', new TextEncoder().encode(text))

/**
 * Returns the SHA-256 of `text`'s UTF-8 bytes in lowercase hex. With `bytes`, cuts it to the first
 * `bytes` bytes (twice as many hex digits).
 */
export async function sha256Hex(text: string, bytes?: number): Promise<string> {
  return [...new Uint8Array(await sha256(text)).slice(0, bytes)]
    .map((byte) => byte.toString(16).padStart(2, '0'))
    .join('')
}
