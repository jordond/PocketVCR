import { useState } from 'react'
import { whole } from '../../lib/format'
import type { JsonObject } from '../../lib/json'
import { ReasonWords, type SimulatorInputs, type Spread, spread, SpreadDefault, SpreadMax } from '../../lib/simulator'
import { Button } from '../../ui/Button'
import { Field } from '../../ui/Field'
import { Select, TextInput } from '../../ui/inputs'

const percent = (count: number, total: number): string =>
  total === 0 ? '0%' : `${((count / total) * 100).toFixed(1)}%`

/**
 * "Spread": resolves that many random install ids, each with the simulator's other facts,
 * and counts them by the arm of one experiment they land in. Shows whether a split comes
 * out near its ranges.
 */
export function SpreadPanel({
  document,
  keys,
  inputs,
  now,
}: {
  document: JsonObject
  keys: string[]
  inputs: SimulatorInputs
  now: number
}) {
  const [picked, setPicked] = useState('')
  const [count, setCount] = useState(String(SpreadDefault))
  const [result, setResult] = useState<{ key: string; spread: Spread } | null>(null)
  const key = keys.includes(picked) ? picked : (keys[0] ?? '')
  const n = Number(count)
  const valid = Number.isInteger(n) && n >= 1 && n <= SpreadMax

  if (keys.length === 0) return null
  return (
    <section className="flex flex-col gap-3 border-t-3 border-ink pt-4">
      <h3 className="font-bold">Spread</h3>
      <p className="text-sm text-muted">
        Generates random install ids, each with the facts above, and counts them by the arm one experiment puts them in.
      </p>
      <div className="flex flex-wrap items-end gap-4">
        <div className="min-w-[220px]">
          <Field label="Experiment">
            {(ids) => (
              <Select ids={ids} value={key} onChange={(event) => setPicked(event.target.value)}>
                {keys.map((each) => (
                  <option key={each} value={each}>
                    {each}
                  </option>
                ))}
              </Select>
            )}
          </Field>
        </div>
        <div className="w-[160px]">
          <Field label="How many" error={valid ? undefined : `A whole number from 1 to ${whole(SpreadMax)}.`}>
            {(ids) => (
              <TextInput
                ids={ids}
                inputMode="numeric"
                value={count}
                onChange={(event) => setCount(event.target.value)}
              />
            )}
          </Field>
        </div>
        <Button
          variant="outline"
          disabled={!valid || key === ''}
          onClick={() => setResult({ key, spread: spread(document, key, inputs, now, n) })}
        >
          Spread
        </Button>
      </div>
      {result !== null && (
        <div role="status" className="overflow-x-auto">
          <table className="w-full max-w-[560px] border-collapse text-left text-sm">
            <caption className="mb-1 text-left font-bold">
              {whole(result.spread.total)} install ids in {result.key}
            </caption>
            <thead>
              <tr>
                {['Arm', 'Installs', 'Share'].map((heading) => (
                  <th key={heading} scope="col" className="border-b-3 border-ink px-3 py-2 font-bold">
                    {heading}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {Object.entries(result.spread.arms).map(([variant, total]) => (
                <tr key={`arm-${variant}`} className="odd:bg-white even:bg-paper">
                  <th scope="row" className="px-3 py-2 font-bold">
                    {variant}
                  </th>
                  <td className="px-3 py-2">{whole(total)}</td>
                  <td className="px-3 py-2">{percent(total, result.spread.total)}</td>
                </tr>
              ))}
              {Object.entries(result.spread.outside).map(([reason, total]) => (
                <tr key={`out-${reason}`} className="odd:bg-white even:bg-paper">
                  <th scope="row" className="px-3 py-2 font-normal">
                    In no arm: {ReasonWords[reason as keyof typeof ReasonWords]}
                  </th>
                  <td className="px-3 py-2">{whole(total)}</td>
                  <td className="px-3 py-2">{percent(total, result.spread.total)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
