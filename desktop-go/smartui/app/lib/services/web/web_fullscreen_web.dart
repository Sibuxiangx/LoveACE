import 'dart:js_interop';
import 'dart:js_interop_unsafe';

JSObject? _doc() {
  final d = globalContext['document'];
  return (d != null && d.isA<JSObject>()) ? d as JSObject : null;
}

bool isWebFullscreen() {
  try {
    final doc = _doc();
    if (doc == null) return false;
    final fs = doc['fullscreenElement'];
    if (fs != null && !fs.isUndefinedOrNull) return true;
    final wk = doc['webkitFullscreenElement'];
    if (wk != null && !wk.isUndefinedOrNull) return true;
    return false;
  } catch (_) {
    return false;
  }
}

bool isWebFullscreenSupported() {
  try {
    final doc = _doc();
    if (doc == null) return false;
    final enabled = doc['fullscreenEnabled'];
    if (enabled != null && enabled.isA<JSBoolean>() && (enabled as JSBoolean).toDart) {
      return true;
    }
    final wkEnabled = doc['webkitFullscreenEnabled'];
    if (wkEnabled != null && wkEnabled.isA<JSBoolean>() && (wkEnabled as JSBoolean).toDart) {
      return true;
    }
    final root = doc['documentElement'];
    if (root != null && root.isA<JSObject>()) {
      final rootObj = root as JSObject;
      if (rootObj['requestFullscreen'] != null && !rootObj['requestFullscreen']!.isUndefinedOrNull) {
        return true;
      }
      if (rootObj['webkitRequestFullscreen'] != null && !rootObj['webkitRequestFullscreen']!.isUndefinedOrNull) {
        return true;
      }
    }
    return false;
  } catch (_) {
    return false;
  }
}

Future<bool> _awaitPossiblePromise(JSAny? result) async {
  if (result == null || result.isUndefinedOrNull) return true;
  if (result.isA<JSPromise>()) {
    await (result as JSPromise).toDart;
  }
  return true;
}

Future<bool> toggleWebFullscreen() async {
  try {
    final doc = _doc();
    if (doc == null) return false;
    if (isWebFullscreen()) {
      final exitFn = doc['exitFullscreen'];
      if (exitFn != null && exitFn.isA<JSFunction>()) {
        return await _awaitPossiblePromise((exitFn as JSFunction).callAsFunction(doc));
      }
      final wkExitFn = doc['webkitExitFullscreen'];
      if (wkExitFn != null && wkExitFn.isA<JSFunction>()) {
        return await _awaitPossiblePromise((wkExitFn as JSFunction).callAsFunction(doc));
      }
      return false;
    }

    final root = doc['documentElement'];
    if (root == null || !root.isA<JSObject>()) return false;
    final rootObj = root as JSObject;

    final reqFn = rootObj['requestFullscreen'];
    if (reqFn != null && reqFn.isA<JSFunction>()) {
      return await _awaitPossiblePromise((reqFn as JSFunction).callAsFunction(rootObj));
    }
    final wkReqFn = rootObj['webkitRequestFullscreen'];
    if (wkReqFn != null && wkReqFn.isA<JSFunction>()) {
      return await _awaitPossiblePromise((wkReqFn as JSFunction).callAsFunction(rootObj));
    }
    return false;
  } catch (_) {
    return false;
  }
}

void Function() subscribeWebFullscreenChange(void Function(bool isFullscreen) onChanged) {
  final doc = _doc();
  if (doc == null) return () {};

  final handler = ((JSAny? _) {
    onChanged(isWebFullscreen());
  }).toJS;

  try {
    doc.callMethod('addEventListener'.toJS, 'fullscreenchange'.toJS, handler);
    doc.callMethod('addEventListener'.toJS, 'webkitfullscreenchange'.toJS, handler);
  } catch (_) {
    // ignore
  }

  return () {
    try {
      doc.callMethod('removeEventListener'.toJS, 'fullscreenchange'.toJS, handler);
      doc.callMethod('removeEventListener'.toJS, 'webkitfullscreenchange'.toJS, handler);
    } catch (_) {
      // ignore
    }
  };
}
