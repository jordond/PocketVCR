import type { AnalyticsMetricId } from '@pocketvcr/shared'
import type { Metric } from './metric'
import { breakdown, flags } from './shapes'
import { prop, sql } from './sql'

export const featuresMetrics: Record<Extract<AnalyticsMetricId, `features.${string}`>, Metric> = {
  'features.look': (context) =>
    flags(context, 'look_saved', ['tracking', 'wear', 'speed', 'shape', 'glass', 'format', 'reset']),
  'features.label': (context) => flags(context, 'label_saved', ['title', 'sleeve', 'artwork', 'date']),
  'features.exportQuality': (context) => breakdown(context, ['export_started'], prop('quality')),
  'features.exportFormat': (context) => breakdown(context, ['export_started'], prop('format')),
  'features.exportOptions': (context) => flags(context, 'export_started', ['text', 'watermark', 'leader', 'own_text']),
  'features.edits': (context) => breakdown(context, ['tape_edited'], prop('action')),
  'features.settings': (context) =>
    breakdown(context, ['setting_changed'], sql`${prop('key')} || ' = ' || ${prop('value')}`),
  'features.deckStyles': (context) => breakdown(context, ['deck_style_changed'], prop('value')),
  'features.soundSets': (context) => breakdown(context, ['sound_set_changed'], prop('value')),
  'features.appIcons': (context) => breakdown(context, ['app_icon_changed'], prop('value')),
}
