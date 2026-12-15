/// Build-time configuration shared by the desktop and web targets.
class AppConfig {
  AppConfig._();

  /// The build target: `desktop` (Go bridge) or `web` (HTTP backend).
  static const String target = String.fromEnvironment(
    'SMART_TARGET',
    defaultValue: 'desktop',
  );

  static bool get isWeb => target == 'web';

  static const String apiBase = String.fromEnvironment(
    'SMART_API_BASE',
    defaultValue: 'https://goace.linota.cn',
  );

  static const String webVersion = String.fromEnvironment(
    'SMART_WEB_VERSION',
    defaultValue: '1.0.0',
  );

  /// Compares the `major.minor.patch` numeric prefix of two versions.
  /// Build metadata (anything after `+`) is ignored. Missing parts count as 0.
  static int compareVersions(String a, String b) {
    List<int> parse(String v) {
      final withoutMeta = v.split('+').first.trim();
      final parts = withoutMeta.split('.');
      final result = <int>[];
      for (var i = 0; i < 3; i++) {
        if (i >= parts.length) {
          result.add(0);
          continue;
        }
        final match = RegExp(r'^\d+').firstMatch(parts[i].trim());
        result.add(match == null ? 0 : int.tryParse(match.group(0)!) ?? 0);
      }
      return result;
    }

    final pa = parse(a);
    final pb = parse(b);
    for (var i = 0; i < 3; i++) {
      if (pa[i] != pb[i]) return pa[i] < pb[i] ? -1 : 1;
    }
    return 0;
  }
}
