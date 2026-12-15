import 'dart:js_interop';

@JS('smartCall')
external JSPromise<JSString> _smartCall(JSString method, JSString args);

Future<String> smartCall(String method, String args) async {
  return (await _smartCall(method.toJS, args.toJS).toDart).toDart;
}
