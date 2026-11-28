// Tells `kit promo record` what to do, on the machine Maestro runs on (.kit/commands/promo/record.ts):
//
// - MARK start or stop, with CLIP: start or stop recording the device's display.
// - MARK pause, with MS: hold the flow that long. Maestro has no wait that ends on time on a
//   screen that never stops moving.
// - MARK tap, with X and Y in percent of the screen; MARK hold, with MS as well: a tap, or a press
//   held that long, sent at once (`adb shell input` on Android, Maestro's XCTest runner on iOS). A
//   Maestro tap on a moving screen waits seconds for it to be still, which would set the clip's pace.
//   IOS_X and IOS_Y, where given, are the point on the iPhone, whose layout differs.
const value = (name) => (typeof globalThis[name] === 'undefined' ? '' : String(globalThis[name]))
const query = ['CLIP', 'MS', 'X', 'Y', 'IOS_X', 'IOS_Y'].map((name) => `${name.toLowerCase()}=${encodeURIComponent(value(name))}`).join('&')
const response = http.post(`http://127.0.0.1:47613/${MARK}?${query}`, { body: '' })
if (!response.ok) throw new Error(`kit promo record answered ${response.status}: ${response.body}`)
