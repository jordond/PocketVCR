declare namespace Cloudflare {
  interface Env {
    /**
     * The secret stamped as `X-Internal-Secret` on every call proxied to the api, whose
     * `requireAdmin` compares it. A Worker secret (`kit env push`), never a var, and never sent to
     * the browser. Declared here because `wrangler types` sees it only on a machine with a
     * `.dev.vars`. Absent on a Worker whose secret was never set: the proxy then sends it blank,
     * and the api refuses the call.
     */
    INTERNAL_API_SECRET?: string
    /**
     * The Access team's domain, `<team>.cloudflareaccess.com`, whose keys sign the tokens `cfAccess`
     * verifies and which is their issuer. Not a secret, but a Worker secret (`kit env push`) so the
     * repo names no team and a deploy cannot drop or blank it. Absent on a Worker whose secret was
     * never set: `cfAccess` then refuses every request.
     */
    CF_ACCESS_TEAM_DOMAIN?: string
  }
}
