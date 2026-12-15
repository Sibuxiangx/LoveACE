import 'dart:js_interop';
import 'dart:js_interop_unsafe';

/// Reloads the current web page, preferring an app-provided helper.
void reloadWebPage() {
  try {
    final fn = globalContext['loveaceForceReload'];
    if (fn != null && fn.isA<JSFunction>()) {
      (fn as JSFunction).callAsFunction();
      return;
    }
  } catch (_) {
    // fall through
  }
  try {
    final window = globalContext['window'];
    if (window != null && window.isA<JSObject>()) {
      final location = (window as JSObject)['location'];
      if (location != null && location.isA<JSObject>()) {
        final reload = (location as JSObject)['reload'];
        if (reload != null && reload.isA<JSFunction>()) {
          (reload as JSFunction).callAsFunction();
          return;
        }
      }
    }
  } catch (_) {
    // fall through
  }
  globalContext.callMethod('eval'.toJS, 'window.location.reload()'.toJS);
}
