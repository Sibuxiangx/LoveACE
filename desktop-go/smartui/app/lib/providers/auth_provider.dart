import 'dart:async';

import 'package:flutter/foundation.dart';

import '../config/app_config.dart';
import '../services/logger_service.dart';
import '../services/web/web_api_client.dart';
import '../services/web/web_idb_store.dart';

enum SmartAuthStatus {
  checking,
  unauthenticated,
  qrLoading,
  qrReady,
  authenticated,
  offlineSnapshot,
}

/// The signed-in school account. On desktop the Go side owns the login; on
/// web the provider drives QR login, token refresh and offline snapshot mode.
class AuthProvider extends ChangeNotifier {
  AuthProvider(String userId)
    : _isWeb = false,
      _api = null,
      _idb = null,
      _credentials = userId.isEmpty
          ? null
          : SmartCredentials(userId: userId),
      _status = userId.isEmpty
          ? SmartAuthStatus.unauthenticated
          : SmartAuthStatus.authenticated;

  AuthProvider.web({
    required WebApiClient api,
    required WebIdbStore idb,
    bool autoInitialize = true,
  }) : _isWeb = true,
       _api = api,
       _idb = idb,
       _credentials = null,
       _status = SmartAuthStatus.checking {
    api.onSessionExpired = _handleSessionExpired;
    api.onVersionInfo = _handleVersionInfo;
    if (autoInitialize) {
      unawaited(initializeWebSession());
    }
  }

  final bool _isWeb;
  final WebApiClient? _api;
  final WebIdbStore? _idb;

  SmartCredentials? _credentials;
  SmartAuthStatus _status;

  QrSessionInfo? _qrSession;
  int _qrCountdownSeconds = 0;
  bool _qrExpired = false;
  String? _authError;
  String? _accountMasked;
  bool _hasOfflineSnapshot = false;
  WebUserSnapshot? _latestSnapshot;

  String _minWebVersion = '';
  String _latestWebVersion = '';

  Timer? _countdownTimer;
  Timer? _pollTimer;
  bool _polling = false;
  bool _initializingWeb = false;
  bool _disposed = false;

  SmartCredentials? get credentials => _credentials;
  SmartAuthStatus get status => _status;
  bool get isWeb => _isWeb;

  QrSessionInfo? get qrSession => _qrSession;
  int get qrCountdownSeconds => _qrCountdownSeconds;
  bool get qrExpired => _qrExpired;
  String? get authError => _authError;
  String? get accountMasked => _accountMasked;
  bool get hasOfflineSnapshot => _hasOfflineSnapshot;
  WebUserSnapshot? get latestSnapshot => _latestSnapshot;

  String get minWebVersion => _minWebVersion;
  String get latestWebVersion => _latestWebVersion;

  bool get forceUpdateRequired =>
      _minWebVersion.isNotEmpty &&
      AppConfig.compareVersions(AppConfig.webVersion, _minWebVersion) < 0;

  bool get optionalUpdateAvailable =>
      _latestWebVersion.isNotEmpty &&
      !forceUpdateRequired &&
      AppConfig.compareVersions(AppConfig.webVersion, _latestWebVersion) < 0;

  void _safeNotify() {
    if (!_disposed) notifyListeners();
  }

  void _handleVersionInfo(String minVersion, String latestVersion) {
    var changed = false;
    if (minVersion.isNotEmpty && minVersion != _minWebVersion) {
      _minWebVersion = minVersion;
      changed = true;
    }
    if (latestVersion.isNotEmpty && latestVersion != _latestWebVersion) {
      _latestWebVersion = latestVersion;
      changed = true;
    }
    if (changed) _safeNotify();
  }

  void _handleSessionExpired() {
    if (!_isWeb || _disposed) return;
    _cancelTimers();
    _credentials = null;
    _accountMasked = null;
    _status = SmartAuthStatus.unauthenticated;
    if (!_initializingWeb) {
      _safeNotify();
      unawaited(startQrSession());
    }
  }

  Future<void> _refreshOfflineSnapshot() async {
    try {
      _latestSnapshot = await _idb!.loadLatestSnapshot();
    } catch (e) {
      LoggerService.warning('读取离线快照失败', error: e);
    }
    _hasOfflineSnapshot = _latestSnapshot != null;
  }

  /// Tries restoring the refresh token; otherwise checks for an offline
  /// snapshot and starts a fresh QR login session.
  Future<void> initializeWebSession() async {
    if (!_isWeb || _disposed) return;
    _status = SmartAuthStatus.checking;
    _authError = null;
    _safeNotify();

    _initializingWeb = true;
    var restored = false;
    try {
      restored = await _api!.restoreAndRefresh();
    } catch (e) {
      LoggerService.warning('恢复登录状态失败', error: e);
      restored = false;
    }
    _initializingWeb = false;
    if (_disposed) return;

    if (restored) {
      _cancelTimers();
      _credentials = SmartCredentials(
        userId: _api!.userId ?? _latestSnapshot?.userId ?? '',
      );
      _accountMasked = _api!.accountMasked;
      _status = SmartAuthStatus.authenticated;
      _qrSession = null;
      _qrExpired = false;
      await _refreshOfflineSnapshot();
      _safeNotify();
      return;
    }

    await _refreshOfflineSnapshot();
    if (_disposed) return;
    _status = SmartAuthStatus.unauthenticated;
    _safeNotify();
    await startQrSession();
  }

  Future<void> startQrSession() async {
    if (!_isWeb || _disposed) return;
    _cancelTimers();
    _polling = false;
    _qrExpired = false;
    _qrSession = null;
    _qrCountdownSeconds = 0;
    _authError = null;
    _status = SmartAuthStatus.qrLoading;
    _safeNotify();

    try {
      final session = await _api!.createQrSession();
      if (_disposed) return;
      _qrSession = session;
      _qrCountdownSeconds = session.expiresIn > 0 ? session.expiresIn : 180;
      _qrExpired = false;
      _status = SmartAuthStatus.qrReady;
      _safeNotify();
      _startCountdown();
      _startPolling(session);
    } catch (e) {
      if (_disposed) return;
      _authError = '获取二维码失败: $e';
      _status = SmartAuthStatus.unauthenticated;
      _safeNotify();
    }
  }

  Future<void> refreshQrSession() => startQrSession();

  void _startCountdown() {
    _countdownTimer?.cancel();
    _countdownTimer = Timer.periodic(const Duration(seconds: 1), (_) {
      if (_disposed) {
        _countdownTimer?.cancel();
        return;
      }
      if (_qrCountdownSeconds > 0) {
        _qrCountdownSeconds--;
      }
      if (_qrCountdownSeconds <= 0) {
        _qrCountdownSeconds = 0;
        _qrExpired = true;
        _cancelTimers();
        _safeNotify();
        return;
      }
      _safeNotify();
    });
  }

  void _startPolling(QrSessionInfo session) {
    _pollTimer?.cancel();
    final seconds = session.interval > 0 ? session.interval : 3;
    _pollTimer = Timer.periodic(Duration(seconds: seconds), (_) {
      unawaited(_pollQr(session));
    });
  }

  Future<void> _pollQr(QrSessionInfo session) async {
    if (_disposed ||
        _polling ||
        _status != SmartAuthStatus.qrReady ||
        _qrExpired) {
      return;
    }
    _polling = true;
    try {
      final result = await _api!.pollQrToken(
        session.sessionId,
        session.pollSecret,
      );
      if (_disposed) return;
      switch (result.status) {
        case QrPollStatus.pending:
          break;
        case QrPollStatus.expired:
          _cancelTimers();
          _qrExpired = true;
          _qrCountdownSeconds = 0;
          _safeNotify();
          break;
        case QrPollStatus.approved:
          _cancelTimers();
          final userId = result.userId ??
              _api!.userId ??
              _latestSnapshot?.userId ??
              '';
          _credentials = SmartCredentials(userId: userId);
          _accountMasked =
              result.accountMasked ?? _api!.accountMasked ?? _accountMasked;
          _authError = null;
          _qrExpired = false;
          _qrSession = null;
          _status = SmartAuthStatus.authenticated;
          await _refreshOfflineSnapshot();
          if (!_disposed) _safeNotify();
          break;
      }
    } catch (e) {
      LoggerService.warning('轮询二维码状态失败', error: e);
    } finally {
      _polling = false;
    }
  }

  /// Enters offline snapshot mode using the cached snapshot's user id.
  void enterOfflineSnapshotMode() {
    if (!_isWeb || _disposed) return;
    final snapshot = _latestSnapshot;
    if (snapshot == null) return;
    _cancelTimers();
    _credentials = SmartCredentials(userId: snapshot.userId);
    _accountMasked = snapshot.accountMasked;
    _authError = null;
    _status = SmartAuthStatus.offlineSnapshot;
    _safeNotify();
  }

  /// Leaves offline snapshot mode and returns to QR login.
  Future<void> exitOfflineMode() async {
    if (!_isWeb || _disposed) return;
    _cancelTimers();
    _credentials = null;
    _accountMasked = null;
    _status = SmartAuthStatus.unauthenticated;
    _safeNotify();
    await _refreshOfflineSnapshot();
    if (!_disposed) _safeNotify();
    await startQrSession();
  }

  Future<void> signOut() async {
    if (!_isWeb || _disposed) return;
    _cancelTimers();
    _polling = false;
    _qrExpired = false;
    _authError = null;
    try {
      await _api!.signOut();
    } catch (e) {
      LoggerService.warning('退出登录失败', error: e);
    }
    if (_disposed) return;
    _credentials = null;
    _accountMasked = null;
    _qrSession = null;
    _qrCountdownSeconds = 0;
    _status = SmartAuthStatus.unauthenticated;
    _safeNotify();
    await startQrSession();
  }

  void _cancelTimers() {
    _countdownTimer?.cancel();
    _countdownTimer = null;
    _pollTimer?.cancel();
    _pollTimer = null;
  }

  @override
  void dispose() {
    _disposed = true;
    _cancelTimers();
    if (_isWeb) {
      _api?.onSessionExpired = null;
      _api?.onVersionInfo = null;
    }
    super.dispose();
  }
}

class SmartCredentials {
  const SmartCredentials({required this.userId});

  final String userId;
}
