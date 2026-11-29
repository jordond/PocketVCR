declare namespace Cloudflare {
  interface Env {
    /**
     * Secret sent as `X-Internal-Secret` on every call proxied to the api. The api's `requireAdmin`
     * compares it. Set it as a Worker secret (`kit env push`), never as a var, and never send it to
     * the browser. Declared here because `wrangler types` sees it only on a machine with a
     * `.dev.vars`. It is absent on a Worker whose secret was never set. The proxy then sends it
     * blank, and the api refuses the call.
     */
    INTERNAL_API_SECRET?: string
    /**
     * Domain of the Access team, `<team>.cloudflareaccess.com`. Its keys sign the tokens `cfAccess`
     * verifies, and it is their issuer. It is not secret, but it is set as a Worker secret (`kit
     * env push`) so the repo names no team and a deploy cannot drop or blank it. It is absent on a
     * Worker whose secret was never set. `cfAccess` then refuses every request.
     */
    CF_ACCESS_TEAM_DOMAIN?: string
  }
}
