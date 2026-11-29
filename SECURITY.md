# Security

## Reporting a vulnerability

Report it privately through GitHub: the repository's **Security** tab, **Report a vulnerability**. Please do not
open a public issue. You will get a reply within 7 days, and a fix or a plan within 30 days of a confirmed
report. Credit goes in the advisory unless you ask otherwise.

## In scope

- The app (Android, iOS and the web app at pocketvcr.com/app) built from this repository.
- The api at `api.pocketvcr.com` (`api/`) and the dashboard (`admin/`).
- The site at pocketvcr.com (`site/`).
- The workflows in `.github/workflows/`.

## Out of scope

- Builds and forks published by someone else.
- Rate limits on public api routes, and reports from automated scanners without a demonstrated impact.
- The third-party services the app uses (RevenueCat, Sentry, the app stores, Cloudflare): report those to them.

Please do not test against the production api in a way that changes data other people see, and do not run
load tests against it.
