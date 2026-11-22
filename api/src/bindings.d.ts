declare namespace Cloudflare {
  interface Env {
    /**
     * The secret the dashboard's Worker stamps as `X-Internal-Secret` on every call it proxies to
     * `/v1/admin/*`, which `requireAdmin` compares. A Worker secret (`kit env push`), never a var in
     * wrangler.jsonc: `.dev.vars` holds it locally and vite.config.ts in the tests. Declared here
     * because `wrangler types` sees it only on a machine with a `.dev.vars`. A Worker without it
     * has it undefined, and then every admin request is refused.
     */
    INTERNAL_API_SECRET: string
    /**
     * A RevenueCat v2 secret key with `charts_metrics:charts:read` only, which the experiment results
     * read the charts with (docs/api.md, "Results"). A Worker secret, as the one above; unset or
     * blank, the results answer `not_connected` and nothing is sent to RevenueCat.
     */
    REVENUECAT_API_KEY?: string
  }
}
