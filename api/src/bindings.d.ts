declare namespace Cloudflare {
  interface Env {
    /**
     * Secret that the dashboard's Worker sends as `X-Internal-Secret` on every call it proxies to
     * `/v1/admin/*`. `requireAdmin` compares it. Set it as a Worker secret (`kit env push`), never
     * as a var in wrangler.jsonc. `.dev.vars` holds it locally and vite.config.ts sets it in the
     * tests. Declared here because `wrangler types` sees it only on a machine with a `.dev.vars`.
     * When a Worker lacks it, the value is undefined and every admin request is refused.
     */
    INTERNAL_API_SECRET: string
    /**
     * RevenueCat v2 secret key with `charts_metrics:charts:read` only. The experiment results use
     * it to read the charts. Set it as a Worker secret, like the one above. When it is unset or
     * blank, the results answer `not_connected` and nothing is sent to RevenueCat.
     */
    REVENUECAT_API_KEY?: string
  }
}
