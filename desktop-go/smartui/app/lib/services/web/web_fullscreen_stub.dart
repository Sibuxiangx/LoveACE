bool isWebFullscreen() => false;

bool isWebFullscreenSupported() => false;

Future<bool> toggleWebFullscreen() async => false;

void Function() subscribeWebFullscreenChange(void Function(bool isFullscreen) onChanged) {
  return () {};
}
