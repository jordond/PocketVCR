import { createReadStream, statSync } from 'node:fs'
import { extname, join, normalize, resolve } from 'node:path'
import type { IncomingMessage, ServerResponse } from 'node:http'
import type { Plugin } from 'vite'

/**
 * Lists what `kit web assemble` copies into the built site, keyed by the path the site serves
 * it at. The dev server reads each in place from build/web-app, so run `kit web assemble`
 * before `kit dev site`.
 */
export const BUILT_MOUNTS: Record<string, string> = {
  '/app/': 'build/web-app',
}

/**
 * Maps file extension to Content-Type for every file the site and the web app serve. Used
 * by the local servers.
 */
export const CONTENT_TYPES: Record<string, string> = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.mjs': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json',
  '.wasm': 'application/wasm',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.webp': 'image/webp',
  '.avif': 'image/avif',
  '.ico': 'image/x-icon',
  '.ttf': 'font/ttf',
  '.otf': 'font/otf',
  '.woff2': 'font/woff2',
  '.webm': 'video/webm',
  '.mp4': 'video/mp4',
  '.xml': 'application/xml',
  '.txt': 'text/plain; charset=utf-8',
}

/**
 * Vite plugin for `astro dev`. Serves each of {@link BUILT_MOUNTS} straight from its directory
 * under `repoRoot`. A request for a directory gets its index.html, a mount's path without its
 * trailing slash redirects to the path with it, and a mount that has not been built returns 404
 * with the path it looked in.
 */
export function builtMounts(repoRoot: string): Plugin {
  const mounts = Object.keys(BUILT_MOUNTS).sort((a, b) => b.length - a.length)
  return {
    name: 'pocketvcr-built-mounts',
    apply: 'serve',
    configureServer(server) {
      // Moves this middleware first once every plugin has added its own. Astro answers a request
      // for a page (one that accepts text/html) with its 404 before a plugin's middleware sees it.
      return () => {
        server.middlewares.stack.unshift({ route: '', handle: mount })
      }
      function mount(req: IncomingMessage, res: ServerResponse, next: () => void) {
        const path = decodeURIComponent((req.url ?? '').split('?')[0] ?? '')
        const mount = mounts.find((prefix) => path === prefix.slice(0, -1) || path.startsWith(prefix))
        if (mount === undefined) return next()
        if (path === mount.slice(0, -1)) {
          res.writeHead(301, { Location: mount })
          return res.end()
        }
        const root = resolve(repoRoot, BUILT_MOUNTS[mount] ?? '')
        let file = normalize(join(root, path.slice(mount.length)))
        if (!file.startsWith(root)) {
          res.statusCode = 403
          return res.end()
        }
        try {
          if (statSync(file).isDirectory()) file = join(file, 'index.html')
          const size = statSync(file).size
          res.writeHead(200, {
            'Content-Type': CONTENT_TYPES[extname(file)] ?? 'application/octet-stream',
            'Content-Length': size,
            'Cache-Control': 'no-store',
          })
          createReadStream(file).pipe(res)
        } catch {
          res.statusCode = 404
          res.end(`Nothing built at ${root}. Run \`kit web assemble\`.`)
        }
      }
    },
  }
}
