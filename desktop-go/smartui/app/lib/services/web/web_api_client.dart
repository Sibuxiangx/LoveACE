import 'dart:convert';

import 'package:http/http.dart' as http;
import 'package:shared_preferences/shared_preferences.dart';

import '../../config/app_config.dart';
import '../../models/backend/uni_response.dart';
import '../../models/jwc/course_schedule_record.dart';
import '../../models/jwc/plan_completion_info.dart';
import '../../models/jwc/plan_option.dart';
import '../../models/jwc/student_schedule.dart';
import '../../models/jwc/term_item.dart';
import '../logger_service.dart';

class WebApiException implements Exception {
  WebApiException(this.message, {this.statusCode = 0, this.code = ''});

  final String message;
  final int statusCode;
  final String code;

  @override
  String toString() =>
      message.isEmpty ? 'WebApiException($statusCode)' : message;
}

class QrSessionInfo {
  const QrSessionInfo({
    required this.sessionId,
    required this.pollSecret,
    required this.challengeId,
    required this.qrUri,
    required this.expiresIn,
    required this.interval,
  });

  final String sessionId;
  final String pollSecret;
  final String challengeId;
  final String qrUri;
  final int expiresIn;
  final int interval;

  factory QrSessionInfo.fromJson(Map<String, dynamic> json) {
    return QrSessionInfo(
      sessionId: json['session_id'] as String? ?? '',
      pollSecret: json['poll_secret'] as String? ?? '',
      challengeId: json['challenge_id'] as String? ?? '',
      qrUri: json['qr_uri'] as String? ?? '',
      expiresIn: (json['expires_in'] as num?)?.toInt() ?? 180,
      interval: (json['interval'] as num?)?.toInt() ?? 3,
    );
  }
}

enum QrPollStatus { pending, approved, expired }

class QrPollResult {
  const QrPollResult._(
    this.status, {
    this.userId,
    this.accountMasked,
    this.accessToken,
    this.refreshToken,
  });

  factory QrPollResult.pending() =>
      const QrPollResult._(QrPollStatus.pending);

  factory QrPollResult.expired() =>
      const QrPollResult._(QrPollStatus.expired);

  factory QrPollResult.approved({
    String? userId,
    String? accountMasked,
    String? accessToken,
    String? refreshToken,
  }) {
    return QrPollResult._(
      QrPollStatus.approved,
      userId: userId,
      accountMasked: accountMasked,
      accessToken: accessToken,
      refreshToken: refreshToken,
    );
  }

  final QrPollStatus status;
  final String? userId;
  final String? accountMasked;
  final String? accessToken;
  final String? refreshToken;

  bool get isApproved => status == QrPollStatus.approved;
  bool get isPending => status == QrPollStatus.pending;
  bool get isExpired => status == QrPollStatus.expired;
}

class SmartBootstrapData {
  const SmartBootstrapData({
    required this.userId,
    required this.accountMasked,
    required this.terms,
    required this.minWebVersion,
    required this.latestWebVersion,
  });

  final String userId;
  final String accountMasked;
  final List<TermItem> terms;
  final String minWebVersion;
  final String latestWebVersion;
}

class CourseOfferingsResult {
  const CourseOfferingsResult({
    this.notModified = false,
    this.records = const [],
    this.fetchedAt,
    this.etag = '',
    this.stale = false,
    this.source = '',
    this.capacityMayBeStale = false,
    this.manualOnly = false,
  });

  final bool notModified;
  final List<CourseScheduleRecord> records;
  final DateTime? fetchedAt;
  final String etag;
  final bool stale;
  final String source;
  final bool capacityMayBeStale;
  final bool manualOnly;
}

class StudentScheduleResult {
  const StudentScheduleResult({
    required this.response,
    required this.stale,
    required this.source,
    this.fetchedAt,
  });

  final StudentScheduleResponse response;
  final bool stale;
  final String source;
  final DateTime? fetchedAt;
}

class SmartDraftData {
  const SmartDraftData({
    required this.termCode,
    this.planId = '',
    this.addedKeys = const [],
    this.removedKeys = const [],
    this.usingClassCurriculum = false,
    this.classMeta,
    this.updatedAt,
  });

  final String termCode;
  final String planId;
  final List<String> addedKeys;
  final List<String> removedKeys;
  final bool usingClassCurriculum;
  final Map<String, dynamic>? classMeta;
  final DateTime? updatedAt;

  factory SmartDraftData.fromJson(Map<String, dynamic> json) {
    return SmartDraftData(
      termCode: json['term_code'] as String? ?? '',
      planId: json['plan_id'] as String? ?? '',
      addedKeys: _asStringList(json['added_keys']),
      removedKeys: _asStringList(json['removed_keys']),
      usingClassCurriculum:
          (json['using_class_curriculum'] as bool?) ?? false,
      classMeta: json['class_meta'] is Map
          ? Map<String, dynamic>.from(json['class_meta'] as Map)
          : null,
      updatedAt: json['updated_at'] is String
          ? DateTime.tryParse(json['updated_at'] as String)
          : null,
    );
  }

  Map<String, dynamic> toJson() {
    return <String, dynamic>{
      'term_code': termCode,
      'plan_id': planId,
      'added_keys': addedKeys,
      'removed_keys': removedKeys,
      'using_class_curriculum': usingClassCurriculum,
      'class_meta': classMeta,
    };
  }

  static List<String> _asStringList(dynamic value) {
    if (value is List) return value.map((e) => e.toString()).toList();
    return const [];
  }
}

/// HTTP client for the LoveACE web backend (/v1/me/smart/* and QR auth).
class WebApiClient {
  WebApiClient({
    http.Client? client,
    String baseUrl = AppConfig.apiBase,
    SharedPreferences? prefs,
    this.onSessionExpired,
    this.onVersionInfo,
  }) : _client = client ?? http.Client(),
       _baseUrl = baseUrl.endsWith('/')
           ? baseUrl.substring(0, baseUrl.length - 1)
           : baseUrl,
       _prefs = prefs;

  static const _kRefreshToken = 'loveace_web_refresh_token';
  static const _kUserId = 'loveace_web_user_id';
  static const _kAccountMasked = 'loveace_web_account_masked';

  final http.Client _client;
  final String _baseUrl;
  final SharedPreferences? _prefs;

  void Function()? onSessionExpired;
  void Function(String minVersion, String latestVersion)? onVersionInfo;

  String? _accessToken;
  String? _refreshToken;
  String? _userId;
  String? _accountMasked;

  bool _restored = false;
  Future<void>? _restoring;
  Future<bool>? _refreshFuture;

  String? get userId => _userId;
  String? get accountMasked => _accountMasked;
  String? get refreshToken => _refreshToken;
  bool get hasRefreshToken =>
      _refreshToken != null && _refreshToken!.isNotEmpty;
  bool get hasAccessToken =>
      _accessToken != null && _accessToken!.isNotEmpty;

  Future<SharedPreferences> _getPrefs() async {
    return _prefs ?? await SharedPreferences.getInstance();
  }

  Future<void> _ensureRestored() async {
    if (_restored) return;
    if (_restoring != null) {
      await _restoring;
      return;
    }
    _restoring = _loadStoredTokens();
    try {
      await _restoring;
    } finally {
      _restoring = null;
      _restored = true;
    }
  }

  Future<void> _loadStoredTokens() async {
    try {
      final prefs = await _getPrefs();
      _refreshToken = prefs.getString(_kRefreshToken);
      _userId = prefs.getString(_kUserId);
      _accountMasked = prefs.getString(_kAccountMasked);
    } catch (e) {
      LoggerService.warning('读取本地令牌失败', error: e);
    }
  }

  Future<void> _persistTokens() async {
    try {
      final prefs = await _getPrefs();
      if (_refreshToken != null && _refreshToken!.isNotEmpty) {
        await prefs.setString(_kRefreshToken, _refreshToken!);
      } else {
        await prefs.remove(_kRefreshToken);
      }
      if (_userId != null && _userId!.isNotEmpty) {
        await prefs.setString(_kUserId, _userId!);
      }
      if (_accountMasked != null) {
        await prefs.setString(_kAccountMasked, _accountMasked!);
      }
    } catch (e) {
      LoggerService.warning('保存本地令牌失败', error: e);
    }
  }

  Future<void> _clearAuth({bool persist = true}) async {
    _accessToken = null;
    _refreshToken = null;
    _userId = null;
    _accountMasked = null;
    if (persist) {
      try {
        final prefs = await _getPrefs();
        await prefs.remove(_kRefreshToken);
        await prefs.remove(_kUserId);
        await prefs.remove(_kAccountMasked);
      } catch (e) {
        LoggerService.warning('清除本地令牌失败', error: e);
      }
    }
  }

  bool _applyTokenPair(dynamic raw) {
    if (raw is! Map) return false;
    final map = Map<String, dynamic>.from(raw);
    final access = map['access_token'] as String?;
    if (access == null || access.isEmpty) return false;
    _accessToken = access;
    final refresh = map['refresh_token'] as String?;
    if (refresh != null && refresh.isNotEmpty) {
      _refreshToken = refresh;
    }
    final user = map['user'];
    if (user is Map) {
      final id = user['id'];
      if (id is String && id.isNotEmpty) _userId = id;
      final masked = user['account_masked'];
      if (masked is String) _accountMasked = masked;
    }
    return true;
  }

  /// Restores persisted tokens and refreshes the access token.
  Future<bool> restoreAndRefresh() async {
    await _ensureRestored();
    if (!hasRefreshToken) return false;
    return _refreshTokens();
  }

  Future<bool> _refreshTokens() {
    final existing = _refreshFuture;
    if (existing != null) return existing;
    final future = _doRefresh();
    _refreshFuture = future;
    future.whenComplete(() {
      if (identical(_refreshFuture, future)) _refreshFuture = null;
    });
    return future;
  }

  Future<bool> _doRefresh() async {
    final token = _refreshToken;
    if (token == null || token.isEmpty) return false;
    try {
      final response = await _client.post(
        _uri('/v1/auth/tokens/refresh'),
        headers: const {'content-type': 'application/json'},
        body: jsonEncode({'refresh_token': token}),
      );
      _observeVersionHeaders(response);
      if (response.statusCode == 200) {
        final decoded = _tryDecode(response.body);
        final data = decoded is Map && decoded['data'] is Map
            ? decoded['data']
            : decoded;
        if (_applyTokenPair(data)) {
          await _persistTokens();
          return true;
        }
      }
    } catch (e) {
      LoggerService.warning('刷新访问令牌失败', error: e);
    }
    await _clearAuth();
    onSessionExpired?.call();
    return false;
  }

  Uri _uri(String path, [Map<String, String>? query]) {
    final base = Uri.parse('$_baseUrl$path');
    if (query == null || query.isEmpty) return base;
    return base.replace(queryParameters: query);
  }

  Future<http.Response> _dispatch(
    String method,
    Uri uri,
    Map<String, String> headers,
    Object? body,
  ) async {
    final request = http.Request(method, uri);
    request.headers.addAll(headers);
    if (body != null) {
      request.body = jsonEncode(body);
    }
    final streamed = await _client.send(request);
    return http.Response.fromStream(streamed);
  }

  Future<http.Response> _send(
    String method,
    String path, {
    Map<String, String>? query,
    Object? body,
    Map<String, String>? headers,
    bool auth = true,
    bool retryOn401 = true,
  }) async {
    await _ensureRestored();
    final requestHeaders = <String, String>{...?headers};
    if (body != null) {
      requestHeaders['content-type'] = 'application/json';
    }
    if (auth && hasAccessToken) {
      requestHeaders['authorization'] = 'Bearer $_accessToken';
    }
    final uri = _uri(path, query);
    final response = await _dispatch(
      method,
      uri,
      requestHeaders,
      body,
    );
    _observeVersionHeaders(response);
    if (response.statusCode == 401 &&
        auth &&
        retryOn401 &&
        hasRefreshToken) {
      final refreshed = await _refreshTokens();
      if (refreshed) {
        final retryHeaders = <String, String>{
          ...requestHeaders,
          'authorization': 'Bearer $_accessToken',
        };
        final retried = await _dispatch(
          method,
          uri,
          retryHeaders,
          body,
        );
        _observeVersionHeaders(retried);
        return retried;
      }
    }
    return response;
  }

  void _observeVersionHeaders(http.Response response) {
    final min = response.headers['x-web-min-version'] ?? '';
    final latest = response.headers['x-web-latest-version'] ?? '';
    if (min.isNotEmpty || latest.isNotEmpty) {
      onVersionInfo?.call(min, latest);
    }
    if (response.statusCode == 426) {
      // Some deployments may report the minimum version only in the body.
      final body = _tryDecode(response.body);
      if (body is Map) {
        final bodyMin = (body['min_web_version'] ?? body['min_version'])
            ?.toString();
        final bodyLatest =
            (body['latest_web_version'] ?? body['latest_version'])?.toString();
        if ((min.isEmpty && bodyMin != null && bodyMin.isNotEmpty) ||
            (latest.isEmpty &&
                bodyLatest != null &&
                bodyLatest.isNotEmpty)) {
          onVersionInfo?.call(
            min.isEmpty ? (bodyMin ?? '') : min,
            latest.isEmpty ? (bodyLatest ?? '') : latest,
          );
        }
      }
    }
  }

  dynamic _tryDecode(String body) {
    if (body.isEmpty) return null;
    try {
      return jsonDecode(body);
    } catch (_) {
      return null;
    }
  }

  String _errorMessage(http.Response response, dynamic body) {
    if (body is Map) {
      for (final key in const [
        'message',
        'detail',
        'error_description',
        'error',
        'title',
      ]) {
        final value = body[key];
        if (value is String && value.isNotEmpty) return value;
      }
    }
    return '请求失败 (HTTP ${response.statusCode})';
  }

  dynamic _requireData(http.Response response) {
    final decoded = _tryDecode(response.body);
    if (response.statusCode < 200 || response.statusCode >= 300) {
      throw WebApiException(
        _errorMessage(response, decoded),
        statusCode: response.statusCode,
        code: decoded is Map ? (decoded['error']?.toString() ?? '') : '',
      );
    }
    if (decoded is Map && decoded.containsKey('data')) {
      return decoded['data'];
    }
    return decoded;
  }

  Map<String, dynamic> _metaOf(http.Response response) {
    final decoded = _tryDecode(response.body);
    if (decoded is Map && decoded['meta'] is Map) {
      return Map<String, dynamic>.from(decoded['meta'] as Map);
    }
    return const {};
  }

  DateTime _metaFetchedAt(http.Response response) {
    final meta = _metaOf(response);
    final raw = meta['fetched_at'];
    if (raw is String) {
      final parsed = DateTime.tryParse(raw);
      if (parsed != null) return parsed;
    }
    return DateTime.now();
  }

  UniResponse<T> _failure<T>(Object error) {
    if (error is WebApiException) {
      final retryable = error.statusCode == 0 || error.statusCode >= 500;
      return UniResponse.failure(
        error.message,
        message: error.message,
        retryable: retryable,
      );
    }
    return UniResponse.failure(
      error.toString(),
      message: '网络请求失败',
      retryable: true,
    );
  }

  // ---- QR OAuth ----

  Future<QrSessionInfo> createQrSession() async {
    final response = await _send(
      'POST',
      '/v1/auth/qr/sessions',
      auth: false,
      body: const {
        'client_name': '彩带小工具 | 智能排课',
        'platform': 'web',
      },
    );
    final data = _requireData(response);
    if (data is! Map) {
      throw WebApiException('二维码会话响应无效', statusCode: response.statusCode);
    }
    return QrSessionInfo.fromJson(Map<String, dynamic>.from(data));
  }

  Future<QrPollResult> pollQrToken(
    String sessionId,
    String pollSecret,
  ) async {
    final response = await _send(
      'POST',
      '/v1/auth/qr/token',
      auth: false,
      body: {
        'session_id': sessionId,
        'poll_secret': pollSecret,
      },
    );
    _observeVersionHeaders(response);
    final decoded = _tryDecode(response.body);
    if (response.statusCode == 200) {
      final data = decoded is Map && decoded['data'] is Map
          ? decoded['data']
          : decoded;
      if (_applyTokenPair(data)) {
        await _persistTokens();
        return QrPollResult.approved(
          userId: _userId,
          accountMasked: _accountMasked,
          accessToken: _accessToken,
          refreshToken: _refreshToken,
        );
      }
      throw WebApiException('登录响应缺少令牌', statusCode: 200);
    }
    final code = decoded is Map ? (decoded['error'] as String? ?? '') : '';
    if (response.statusCode == 400) {
      if (code == 'authorization_pending') {
        return QrPollResult.pending();
      }
      if (code == 'expired_token' || code == 'invalid_grant') {
        return QrPollResult.expired();
      }
    }
    throw WebApiException(
      _errorMessage(response, decoded),
      statusCode: response.statusCode,
      code: code,
    );
  }

  Future<void> signOut() async {
    try {
      if (hasAccessToken) {
        await _send(
          'DELETE',
          '/v1/auth/sessions/current',
          retryOn401: false,
        );
      }
    } catch (e) {
      LoggerService.warning('注销会话失败（忽略）', error: e);
    }
    await _clearAuth();
  }

  // ---- Smart endpoints ----

  Future<UniResponse<SmartBootstrapData>> getBootstrap() async {
    try {
      final response = await _send('GET', '/v1/me/smart/bootstrap');
      final data = _requireData(response);
      if (data is! Map) {
        throw WebApiException('引导数据无效', statusCode: response.statusCode);
      }
      final map = Map<String, dynamic>.from(data);
      final minVer = map['min_web_version'] as String? ?? '';
      final latestVer = map['latest_web_version'] as String? ?? '';
      if (minVer.isNotEmpty || latestVer.isNotEmpty) {
        onVersionInfo?.call(minVer, latestVer);
      }
      final terms = <TermItem>[];
      final rawTerms = map['terms'];
      if (rawTerms is List) {
        for (final item in rawTerms) {
          if (item is Map) {
            terms.add(TermItem.fromJson(Map<String, dynamic>.from(item)));
          }
        }
      }
      return UniResponse.success(
        SmartBootstrapData(
          userId: map['user_id'] as String? ?? _userId ?? '',
          accountMasked:
              map['account_masked'] as String? ?? _accountMasked ?? '',
          terms: terms,
          minWebVersion: minVer,
          latestWebVersion: latestVer,
        ),
      );
    } catch (e) {
      return _failure<SmartBootstrapData>(e);
    }
  }

  Future<UniResponse<CourseOfferingsResult>> getOfferings(
    String termCode, {
    bool forceRefresh = false,
    String? ifNoneMatch,
  }) async {
    try {
      final headers = <String, String>{};
      if (!forceRefresh &&
          ifNoneMatch != null &&
          ifNoneMatch.isNotEmpty) {
        headers['if-none-match'] = ifNoneMatch;
      }
      final response = await _send(
        'GET',
        '/v1/me/smart/offerings',
        query: {
          'term': termCode,
          'refresh': forceRefresh ? '1' : '0',
        },
        headers: headers,
      );
      if (response.statusCode == 304) {
        return UniResponse.success(
          CourseOfferingsResult(
            notModified: true,
            etag: response.headers['etag'] ?? ifNoneMatch ?? '',
          ),
        );
      }
      final data = _requireData(response);
      if (data is! Map) {
        throw WebApiException('开课数据无效', statusCode: response.statusCode);
      }
      final map = Map<String, dynamic>.from(data);
      final records = <CourseScheduleRecord>[];
      final rawRecords = map['records'];
      if (rawRecords is List) {
        for (final item in rawRecords) {
          if (item is Map) {
            records.add(
              CourseScheduleRecord.fromJson(
                Map<String, dynamic>.from(item),
              ),
            );
          }
        }
      }
      DateTime fetchedAt;
      final fetchedMs = (map['fetched_at_ms'] as num?)?.toInt();
      if (fetchedMs != null && fetchedMs > 0) {
        fetchedAt = DateTime.fromMillisecondsSinceEpoch(fetchedMs);
      } else {
        final fetchedStr = map['fetched_at'] as String?;
        fetchedAt = (fetchedStr == null
                ? null
                : DateTime.tryParse(fetchedStr)) ??
            _metaFetchedAt(response);
      }
      final etag = response.headers['etag'] ?? (map['etag'] as String? ?? '');
      final meta = _metaOf(response);
      final stale = (meta['stale'] as bool?) ?? false;
      final source = (meta['source'] as String?) ?? '';
      final capacityMayBeStale =
          (map['capacity_may_be_stale'] as bool?) ?? (stale || source == 'pinned');
      final manualOnly = (map['manual_only'] as bool?) ?? false;
      return UniResponse.success(
        CourseOfferingsResult(
          records: records,
          fetchedAt: fetchedAt,
          etag: etag,
          stale: stale,
          source: source,
          capacityMayBeStale: capacityMayBeStale,
          manualOnly: manualOnly,
        ),
      );
    } catch (e) {
      return _failure<CourseOfferingsResult>(e);
    }
  }

  Future<UniResponse<PlanCompletionInfo>> getPlanCompletion({
    String? planId,
    bool forceRefresh = false,
  }) async {
    try {
      final query = <String, String>{};
      if (planId != null && planId.isNotEmpty) {
        query['plan_id'] = planId;
      }
      if (forceRefresh) {
        query['refresh'] = '1';
      }
      final response = await _send(
        'GET',
        '/v1/me/smart/plan',
        query: query.isEmpty ? null : query,
      );
      final data = _requireData(response);
      if (data is Map) {
        final map = Map<String, dynamic>.from(data);
        final kind = map['kind'] as String?;
        if (kind == 'needs_selection') {
          final rawSelection = map['selection'];
          if (rawSelection is Map) {
            return UniResponse.needSelection(
              PlanSelectionResponse.fromJson(
                Map<String, dynamic>.from(rawSelection),
              ),
            );
          }
        }
        if (kind == 'info') {
          final rawInfo = map['info'];
          if (rawInfo is Map) {
            return UniResponse.success(
              PlanCompletionInfo.fromJson(
                Map<String, dynamic>.from(rawInfo),
              ),
            );
          }
        }
        if (map.containsKey('plan_name')) {
          return UniResponse.success(PlanCompletionInfo.fromJson(map));
        }
      }
      throw WebApiException('培养方案响应无效', statusCode: response.statusCode);
    } catch (e) {
      return _failure<PlanCompletionInfo>(e);
    }
  }

  Future<UniResponse<StudentScheduleResult>> getStudentSchedule(
    String termCode, {
    bool forceRefresh = false,
  }) async {
    try {
      final response = await _send(
        'GET',
        '/v1/me/smart/schedule',
        query: {
          'term': termCode,
          'refresh': forceRefresh ? '1' : '0',
        },
      );
      final data = _requireData(response);
      if (data is! Map) {
        throw WebApiException('课表响应无效', statusCode: response.statusCode);
      }
      final schedule = StudentScheduleResponse.fromJson(
        Map<String, dynamic>.from(data),
      );
      final meta = _metaOf(response);
      return UniResponse.success(
        StudentScheduleResult(
          response: schedule,
          stale: (meta['stale'] as bool?) ?? false,
          source: (meta['source'] as String?) ?? '',
          fetchedAt: _metaFetchedAt(response),
        ),
      );
    } catch (e) {
      return _failure<StudentScheduleResult>(e);
    }
  }

  Future<UniResponse<SmartDraftData>> getDraft(String termCode) async {
    try {
      final response = await _send(
        'GET',
        '/v1/me/smart/draft',
        query: {'term': termCode},
      );
      final data = _requireData(response);
      if (data is! Map) {
        throw WebApiException('草稿响应无效', statusCode: response.statusCode);
      }
      return UniResponse.success(
        SmartDraftData.fromJson(Map<String, dynamic>.from(data)),
      );
    } catch (e) {
      return _failure<SmartDraftData>(e);
    }
  }

  Future<void> putDraft(SmartDraftData draft) async {
    final response = await _send(
      'PUT',
      '/v1/me/smart/draft',
      body: draft.toJson(),
    );
    _requireData(response);
  }

  Future<Map<String, int>> getPopularity(String termCode) async {
    final response = await _send(
      'GET',
      '/v1/me/smart/offerings/popularity',
      query: {'term': termCode},
    );
    final data = _requireData(response);
    final counts = <String, int>{};
    if (data is Map) {
      final rawCounts = data['counts'];
      if (rawCounts is Map) {
        rawCounts.forEach((key, value) {
          if (value is num) counts[key.toString()] = value.toInt();
        });
      }
    }
    return counts;
  }

  // ---- Class curriculum ----

  Future<UniResponse<List<TermItem>>> getClassTerms() async {
    try {
      final response = await _send(
        'GET',
        '/v1/me/smart/class-curriculum/terms',
      );
      final data = _requireData(response);
      final list = <TermItem>[];
      if (data is List) {
        for (final item in data) {
          if (item is Map) {
            list.add(TermItem.fromJson(Map<String, dynamic>.from(item)));
          }
        }
      }
      return UniResponse.success(list);
    } catch (e) {
      return _failure<List<TermItem>>(e);
    }
  }

  Future<UniResponse<List<Map<String, dynamic>>>> getDepartments() async {
    return _getMapList('/v1/me/smart/class-curriculum/departments');
  }

  Future<UniResponse<List<Map<String, dynamic>>>> getSubjects(
    String departmentCode,
  ) async {
    return _getMapList(
      '/v1/me/smart/class-curriculum/subjects',
      query: {'department': departmentCode},
    );
  }

  Future<UniResponse<List<Map<String, dynamic>>>> queryClasses(
    String planCode,
    String departmentCode,
    String? subjectCode,
  ) async {
    final query = <String, String>{
      'plan_code': planCode,
      'department': departmentCode,
    };
    if (subjectCode != null && subjectCode.isNotEmpty) {
      query['subject'] = subjectCode;
    }
    return _getMapList(
      '/v1/me/smart/class-curriculum/classes',
      query: query,
    );
  }

  Future<UniResponse<List<Map<String, dynamic>>>> queryClassCurriculum(
    String planCode,
    String classCode,
  ) async {
    return _getMapList(
      '/v1/me/smart/class-curriculum/courses',
      query: {'plan_code': planCode, 'class_code': classCode},
    );
  }

  Future<UniResponse<List<Map<String, dynamic>>>> _getMapList(
    String path, {
    Map<String, String>? query,
  }) async {
    try {
      final response = await _send('GET', path, query: query);
      final data = _requireData(response);
      final list = <Map<String, dynamic>>[];
      if (data is List) {
        for (final item in data) {
          if (item is Map) {
            list.add(Map<String, dynamic>.from(item));
          }
        }
      }
      return UniResponse.success(list);
    } catch (e) {
      return _failure<List<Map<String, dynamic>>>(e);
    }
  }
}
