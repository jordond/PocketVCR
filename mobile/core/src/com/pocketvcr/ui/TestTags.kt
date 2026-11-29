package com.pocketvcr.ui

/**
 * Tags only the controls a UI automation flow cannot find by their text, because the same words show elsewhere.
 */
internal object TestTags {
  const val TransportRewind = "transport_rewind"
  const val TransportPlay = "transport_play"
  const val TransportFastForward = "transport_fast_forward"
  const val ExportStart = "export_start"
  const val TrimTabStart = "trim_tab_start"
  const val TrimTabEnd = "trim_tab_end"
  const val TrimKeyStart = "trim_key_start"
  const val TrimKeyEnd = "trim_key_end"
  const val TrimReadoutStart = "trim_readout_start"
  const val TrimReadoutEnd = "trim_readout_end"
}
