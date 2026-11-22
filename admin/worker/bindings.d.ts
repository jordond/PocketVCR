declare namespace Cloudflare {
  interface Env {
    /**
     * The secret stamped as `X-Internal-Secret` on every call proxied to the api, whose
     * `requireAdmin` compares it. A Worker secret (`kit env push`), never a var, and never sent to
     * the browser. Declared here because `wrangler types` sees it only on a machine with a
     * `.dev.vars`.
     */
    INTERNAL_API_SECRET: string
  }
}
