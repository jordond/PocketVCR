package app.bekindrewind.core.platform.background

class FakeExportBackground : ExportBackground {
  val events = mutableListOf<String>()
  var cancel: (() -> Unit)? = null

  override fun begin(
    name: String,
    cancel: () -> Unit,
  ) {
    this.cancel = cancel
    events += "begin $name"
  }

  override fun progress(fraction: Float) {
    events += "progress $fraction"
  }

  override fun end() {
    events += "end"
  }
}
