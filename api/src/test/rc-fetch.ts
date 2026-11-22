// A stand-in for `fetch` that answers RevenueCat's chart calls from the fixtures and records each one,
// so no test sends anything anywhere.

export type Sent = { url: URL; authorization: string | null }

export type Answer = () => Response

/** Answers in turn, the last one again once they run out. A call with no answer throws. */
export function stubFetch(...answers: Answer[]) {
  const calls: Sent[] = []
  const fetchImpl = (async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = new URL(input instanceof Request ? input.url : input.toString())
    calls.push({ url, authorization: new Headers(init?.headers).get('authorization') })
    const answer = answers[Math.min(calls.length, answers.length) - 1]
    if (answer === undefined) throw new Error(`no answer stubbed for ${url.toString()}`)
    return answer()
  }) as typeof fetch
  return { fetchImpl, calls }
}

/** Answers by the chart a call names: [routes] maps `options` or a chart name to its answer. */
export function routeFetch(routes: Record<string, Answer>) {
  const calls: Sent[] = []
  const fetchImpl = (async (input: RequestInfo | URL, init?: RequestInit) => {
    const url = new URL(input instanceof Request ? input.url : input.toString())
    calls.push({ url, authorization: new Headers(init?.headers).get('authorization') })
    const [, chart, options] = /\/charts\/([^/?]+)(\/options)?$/.exec(url.pathname) ?? []
    const answer = routes[options === undefined ? (chart ?? '') : 'options']
    if (answer === undefined) throw new Error(`no answer stubbed for ${url.toString()}`)
    return answer()
  }) as typeof fetch
  return { fetchImpl, calls }
}

export const json =
  (body: unknown, status = 200, headers: Record<string, string> = {}): Answer =>
  () =>
    Response.json(body, { status, headers })

/** The chart a call asked for, or `options`, for asserting the order of calls. */
export const chartOf = ({ url }: Sent): string => {
  const [, chart, options] = /\/charts\/([^/?]+)(\/options)?$/.exec(url.pathname) ?? []
  return options === undefined ? (chart ?? url.pathname) : 'options'
}
