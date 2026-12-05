// `kit leader-bars` writes the picture a Broadcast copy's leader shows: full-height vertical 75% colour bars.
// The PNG is committed, so run it only to change the bars.
// It is tall so one picture, centred at the frame's width, covers every shape up to 9:21 and the frame cuts off the
// rest (scale 1 in CompositionFactory.leader).
import { defineCommand, requireProject } from '@jordond/kit'
import { mkdir, writeFile } from 'node:fs/promises'
import path from 'node:path'
import { deflateSync } from 'node:zlib'

const OUTPUT = 'mobile/core/composeResources/files/leader/bars.png'
const BAR_WIDTH = 100
const HEIGHT = 1800
/**
 * 75% of full scale, as the bars a station sends before a programme.
 */
const LEVEL = 191
const BARS: [number, number, number][] = [
  [LEVEL, LEVEL, LEVEL],
  [LEVEL, LEVEL, 0],
  [0, LEVEL, LEVEL],
  [0, LEVEL, 0],
  [LEVEL, 0, LEVEL],
  [LEVEL, 0, 0],
  [0, 0, LEVEL],
]

const CRC_TABLE = Uint32Array.from({ length: 256 }, (_, n) => {
  let c = n
  for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1
  return c >>> 0
})

function crc32(bytes: Uint8Array): number {
  let c = 0xffffffff
  for (const byte of bytes) c = (CRC_TABLE[(c ^ byte) & 0xff] ?? 0) ^ (c >>> 8)
  return (c ^ 0xffffffff) >>> 0
}

function chunk(type: string, data: Uint8Array): Buffer {
  const body = Buffer.concat([Buffer.from(type, 'ascii'), data])
  const out = Buffer.alloc(body.length + 8)
  out.writeUInt32BE(data.length, 0)
  body.copy(out, 4)
  out.writeUInt32BE(crc32(body), body.length + 4)
  return out
}

/**
 * Builds an 8-bit RGB PNG with no colour chunks, which filmstrip reads as sRGB.
 */
function bars(): Buffer {
  const width = BAR_WIDTH * BARS.length
  const row = Buffer.alloc(1 + width * 3)
  BARS.forEach((colour, bar) => {
    for (let x = bar * BAR_WIDTH; x < (bar + 1) * BAR_WIDTH; x++) row.set(colour, 1 + x * 3)
  })
  // Filter type 2 (Up) repeats the row above, so every row after the first is zeros.
  const same = Buffer.alloc(row.length)
  same[0] = 2
  const header = Buffer.alloc(13)
  header.writeUInt32BE(width, 0)
  header.writeUInt32BE(HEIGHT, 4)
  header.set([8, 2, 0, 0, 0], 8)
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    chunk('IHDR', header),
    chunk('IDAT', deflateSync(Buffer.concat([row, ...Array.from({ length: HEIGHT - 1 }, () => same)]), { level: 9 })),
    chunk('IEND', new Uint8Array()),
  ])
}

export default defineCommand({
  description: "Write the colour bars a Broadcast copy's leader shows",
  group: 'Develop',
  examples: 'kit leader-bars\nkit leader-bars --dry-run   # build the picture, write nothing',
  async run(ctx) {
    const file = path.join(requireProject(ctx).root, OUTPUT)
    const png = bars()
    if (!ctx.flags.dryRun) {
      await mkdir(path.dirname(file), { recursive: true })
      await writeFile(file, png)
    }
    if (ctx.flags.json) {
      process.stdout.write(`${JSON.stringify({ file: OUTPUT, bytes: png.length, written: !ctx.flags.dryRun })}\n`)
      return
    }
    ctx.log.success(`${ctx.flags.dryRun ? 'would write' : 'wrote'} ${OUTPUT} (${png.length} bytes)`)
  },
})
