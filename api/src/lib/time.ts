export const HourMs = 60 * 60 * 1000
export const DayMs = 24 * HourMs
export const WeekMs = 7 * DayMs

/**
 * Formats the UTC day of `epochMs` as `YYYY-MM-DD`.
 */
export const utcDay = (epochMs: number): string => new Date(epochMs).toISOString().slice(0, 10)
