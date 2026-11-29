import { z } from 'zod'

/**
 * A null reads as absent, so a field's default or its absence applies, as in the app's reader.
 */
export const nullAsAbsent = <T extends z.ZodType>(schema: T) =>
  z.preprocess((value) => (value === null ? undefined : value), schema)

/**
 * A list whose items that do not parse as `item` are skipped. Anything but a list reads as absent.
 */
export const skipping = <T extends z.ZodType>(item: T) =>
  z.preprocess(
    (value) => (Array.isArray(value) ? value.filter((entry) => item.safeParse(entry).success) : undefined),
    z.array(item).default([]),
  )

export const isObject = (value: unknown): value is Record<string, unknown> =>
  typeof value === 'object' && value !== null && !Array.isArray(value)

/**
 * A record whose entries that do not parse as `entry` are skipped. Anything but an object reads as absent.
 */
export const skippingRecord = <T extends z.ZodType>(entry: T) =>
  z.preprocess(
    (value) =>
      isObject(value)
        ? Object.fromEntries(Object.entries(value).filter(([, each]) => entry.safeParse(each).success))
        : undefined,
    z.record(z.string(), entry).default({}),
  )

/**
 * A value that does not parse as `schema` reads as absent, so the default applies.
 */
export const orAbsent = <T extends z.ZodType>(schema: T) =>
  z.preprocess((value) => (schema.safeParse(value).success ? value : undefined), schema)
