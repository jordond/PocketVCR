package app.bekindrewind.ui

/**
 * Identifiers for the few controls a UI automation flow cannot find by their text, because the
 * same words are on screen somewhere else.
 */
object TestTags {
  const val TransportRewind = "transport_rewind"
  const val TransportPlay = "transport_play"
  const val TransportFastForward = "transport_fast_forward"
  const val ExportStart = "export_start"
}
