import 'dart:convert';

import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';
import 'package:idb_shim/idb_shim.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'package:smart_ui/config/app_config.dart';
import 'package:smart_ui/models/jwc/course_schedule_record.dart';
import 'package:smart_ui/providers/smart_course_selection_provider.dart';
import 'package:smart_ui/services/jwc/jwc_service.dart';
import 'package:smart_ui/services/web/web_api_client.dart';
import 'package:smart_ui/services/web/web_fullscreen.dart';
import 'package:smart_ui/services/web/web_idb_store.dart';

CourseScheduleRecord _record({
  required String kch,
  required String kxh,
  required String kcm,
  int? skxq,
  int? skjc,
  int? cxjc,
  String? skzc = '111111111111111111111111',
}) {
  return CourseScheduleRecord(
    kch: kch,
    kxh: kxh,
    kcm: kcm,
    xf: 2,
    skxq: skxq,
    skjc: skjc,
    cxjc: cxjc,
    skzc: skzc,
    xqm: '主校区',
  );
}

Future<WebApiClient> _clientWithPrefs(
  MockClient mock, {
  Map<String, Object> extraPrefs = const {},
}) async {
  SharedPreferences.setMockInitialValues({
    'loveace_web_refresh_token': 'refresh-1',
    'loveace_web_user_id': 'u1',
    'loveace_web_account_masked': '138****0000',
    ...extraPrefs,
  });
  final prefs = await SharedPreferences.getInstance();
  return WebApiClient(
    client: mock,
    baseUrl: 'https://example.test',
    prefs: prefs,
  );
}

void main() {
  TestWidgetsFlutterBinding.ensureInitialized();

  group('AppConfig.compareVersions', () {
    test('ignores build metadata', () {
      expect(AppConfig.compareVersions('1.0.0+abc', '1.0.1'), -1);
      expect(AppConfig.compareVersions('1.0.0+abc', '1.0.0'), 0);
      expect(AppConfig.compareVersions('1.0.1', '1.0.0+zzz'), 1);
    });

    test('compares numerically, not lexicographically', () {
      expect(AppConfig.compareVersions('1.2.0', '1.10.0'), -1);
      expect(AppConfig.compareVersions('1.10.0', '1.2.0'), 1);
      expect(AppConfig.compareVersions('2', '2.0.0'), 0);
      expect(AppConfig.compareVersions('1.2', '1.2.1'), -1);
    });
  });

  group('WebIdbStore', () {
    test('saves and loads offerings', () async {
      final store = WebIdbStore(factory: idbFactoryMemory);
      final records = [
        _record(kch: 'A1', kxh: '01', kcm: '数学', skxq: 1, skjc: 1, cxjc: 2),
        _record(kch: 'B2', kxh: '02', kcm: '物理', skxq: 3, skjc: 3, cxjc: 2),
      ];
      final fetchedAt = DateTime.fromMillisecondsSinceEpoch(1700000000000);
      await store.saveOfferings(
        'term-offerings',
        fetchedAt: fetchedAt,
        etag: 'etag-1',
        records: records,
      );
      final cached = await store.loadOfferings('term-offerings');
      expect(cached, isNotNull);
      expect(cached!.etag, 'etag-1');
      expect(cached.fetchedAt, fetchedAt);
      expect(cached.records.length, 2);
      expect(cached.records.first.kch, 'A1');
      expect(cached.records.first.kcm, '数学');
    });

    test('saves/loads snapshots and latest snapshot', () async {
      final store = WebIdbStore(factory: idbFactoryMemory);
      final first = WebUserSnapshot(
        key: 'u1_t1',
        userId: 'u1',
        termCode: 't1',
        accountMasked: '138****0000',
        planId: 'plan-1',
        planCompletion: {'plan_name': 'P', 'major': 'M', 'grade': '2024', 'categories': []},
        studentSchedule: {'all_units': 0.0, 'date_list': []},
        addedKeys: ['C1_01'],
        removedKeys: ['C2_02'],
        usingClassCurriculum: false,
        classCurriculumName: '班级A',
        classCurriculumCourses: [
          {'kch': 'X1', 'kxh': '01', 'kcm': '班级课'},
        ],
        baseScheduleSnapshot: ['BASE_01'],
        updatedAtMs: 1700000000001,
      );
      await store.saveUserSnapshot(first);
      final loaded = await store.loadUserSnapshot('u1', 't1');
      expect(loaded, isNotNull);
      expect(loaded!.planId, 'plan-1');
      expect(loaded.addedKeys, ['C1_01']);
      expect(loaded.removedKeys, ['C2_02']);
      expect(loaded.baseScheduleSnapshot, ['BASE_01']);
      expect(loaded.classCurriculumName, '班级A');

      final second = first.copyWith(key: 'u1_t2', termCode: 't2');
      await store.saveUserSnapshot(second);
      final latest = await store.loadLatestSnapshot();
      expect(latest, isNotNull);
      expect(latest!.termCode, 't2');
    });
  });

  group('WebApiClient', () {
    test('concurrent 401 responses share a single refresh request', () async {
      var refreshCalls = 0;
      final mock = MockClient((request) async {
        if (request.url.path == '/v1/auth/tokens/refresh') {
          refreshCalls++;
          await Future<void>.delayed(const Duration(milliseconds: 20));
          return http.Response(
            jsonEncode({
              'data': {
                'access_token': 'new-access',
                'refresh_token': 'new-refresh',
                'user': {'id': 'u1', 'account_masked': '138****0000'},
              },
            }),
            200,
            headers: {'content-type': 'application/json'},
          );
        }
        if (request.url.path == '/v1/me/smart/bootstrap') {
          if (request.headers['authorization'] != 'Bearer new-access') {
            return http.Response(
              jsonEncode({'error': 'unauthorized'}),
              401,
              headers: {'content-type': 'application/json'},
            );
          }
          return http.Response(
            jsonEncode({
              'data': {
                'user_id': 'u1',
                'account_masked': '138****0000',
                'terms': [],
              },
            }),
            200,
            headers: {'content-type': 'application/json'},
          );
        }
        return http.Response('not found', 404);
      });

      final client = await _clientWithPrefs(mock);
      final results = await Future.wait([
        client.getBootstrap(),
        client.getBootstrap(),
        client.getBootstrap(),
      ]);
      expect(refreshCalls, 1);
      for (final r in results) {
        expect(r.success, isTrue);
        expect(r.data?.userId, 'u1');
      }
    });

    test('getOfferings sends If-None-Match and handles 304', () async {
      String? seenIfNoneMatch;
      final mock = MockClient((request) async {
        seenIfNoneMatch = request.headers['if-none-match'];
        expect(request.url.path, '/v1/me/smart/offerings');
        expect(request.url.queryParameters['term'], '2024-1');
        if (seenIfNoneMatch == '"etag-abc"') {
          return http.Response('', 304, headers: {'etag': '"etag-abc"'});
        }
        return http.Response('unexpected', 500);
      });
      final client = await _clientWithPrefs(mock);
      final response = await client.getOfferings(
        '2024-1',
        ifNoneMatch: '"etag-abc"',
      );
      expect(seenIfNoneMatch, '"etag-abc"');
      expect(response.success, isTrue);
      expect(response.data?.notModified, isTrue);
      expect(response.data?.etag, '"etag-abc"');
    });

    test('getPlanCompletion maps needs_selection to needsSelection', () async {
      final mock = MockClient((request) async {
        expect(request.url.path, '/v1/me/smart/plan');
        return http.Response(
          jsonEncode({
            'data': {
              'kind': 'needs_selection',
              'selection': {
                'options': [
                  {
                    'plan_id': 'plan-a',
                    'plan_name': '主修方案',
                    'plan_type': '主修',
                    'is_current': true,
                  },
                ],
                'hint': '请选择培养方案',
              },
            },
          }),
          200,
          headers: {'content-type': 'application/json'},
        );
      });
      final client = await _clientWithPrefs(mock);
      final response = await client.getPlanCompletion();
      expect(response.needsSelection, isTrue);
      expect(response.success, isFalse);
      expect(response.selectionData, isNotNull);
    });

    test('X-Web-Min-Version header updates onVersionInfo', () async {
      String? minSeen;
      String? latestSeen;
      final mock = MockClient((request) async {
        return http.Response(
          jsonEncode({
            'data': {'user_id': 'u1', 'account_masked': '138****0000', 'terms': []},
          }),
          200,
          headers: {
            'content-type': 'application/json',
            'x-web-min-version': '2.3.0',
            'x-web-latest-version': '2.4.0',
          },
        );
      });
      final client = await _clientWithPrefs(mock);
      client.onVersionInfo = (min, latest) {
        minSeen = min;
        latestSeen = latest;
      };
      final response = await client.getBootstrap();
      expect(response.success, isTrue);
      expect(minSeen, '2.3.0');
      expect(latestSeen, '2.4.0');
    });
  });

  group('SmartCourseSelectionProvider.initializeOffline', () {
    test('restores timetable, simulated picks and conflict detection', () async {
      final store = WebIdbStore(factory: idbFactoryMemory);
      const term = '2024-offline-1';
      final offerings = [
        _record(kch: 'C1', kxh: '01', kcm: '数学', skxq: 1, skjc: 1, cxjc: 2),
        _record(kch: 'C2', kxh: '01', kcm: '物理', skxq: 1, skjc: 2, cxjc: 1),
        _record(kch: 'C3', kxh: '01', kcm: '化学', skxq: 2, skjc: 1, cxjc: 2),
      ];
      await store.saveOfferings(
        term,
        fetchedAt: DateTime.fromMillisecondsSinceEpoch(1700000000000),
        etag: 'e1',
        records: offerings,
      );

      final snapshot = WebUserSnapshot(
        key: 'u1_$term',
        userId: 'u1',
        termCode: term,
        accountMasked: '138****0000',
        planId: 'plan-a',
        planCompletion: {
          'plan_name': '主修方案',
          'major': '软件工程',
          'grade': '2024',
          'categories': [],
        },
        studentSchedule: {
          'all_units': 20.0,
          'date_list': [
            {
              'select_course_list': [
                {
                  'id': {
                    'coure_number': 'BASE',
                    'coure_sequence_number': '01',
                    'student_number': 'S1',
                  },
                  'course_name': '基础课',
                  'unit': 3.0,
                  'time_and_place_list': [
                    {
                      'class_week': '111111111111111111111111',
                      'class_day': 1,
                      'class_sessions': 1,
                      'continuing_session': 2,
                    },
                  ],
                },
              ],
            },
          ],
        },
        addedKeys: ['C3_01'],
        removedKeys: const [],
        baseScheduleSnapshot: ['BASE_01'],
        updatedAtMs: 1700000000000,
      );

      final client = WebApiClient(
        client: MockClient((request) async => http.Response('offline', 503)),
        baseUrl: 'https://example.test',
      );
      final provider = SmartCourseSelectionProvider(
        JWCService.web(client, store),
        webIdb: store,
      );
      await provider.initializeOffline(snapshot);

      expect(provider.state, SmartCourseSelectionState.loaded);
      expect(provider.isOfflineMode, isTrue);
      expect(provider.isStaleData, isTrue);
      expect(provider.selectedTermCode, term);
      expect(provider.planCompletion?.planName, '主修方案');
      expect(provider.studentSchedule?.courses.length, 1);
      expect(provider.currentSelectedCourses, ['C3_01']);
      expect(provider.availableCourses.length, 3);
      expect(provider.isCourseInSchedule('C3_01'), isTrue);
      expect(provider.isCourseInSchedule('BASE_01'), isTrue);
      expect(provider.isOfflineMode, isTrue);

      provider.setFilter(planOnly: false, outOfPlanOnly: false);
      final slotCourses = provider.getCoursesForTimeSlot(2, 1);
      expect(slotCourses.map((c) => c.kch), ['C3']);

      final conflicting = provider.availableCourses.firstWhere(
        (c) => c.kch == 'C2',
      );
      final nonConflicting = provider.availableCourses.firstWhere(
        (c) => c.kch == 'C3',
      );
      expect(provider.checkConflict(conflicting), isTrue);
      expect(provider.checkConflict(nonConflicting), isFalse);

      provider.dispose();
    });

    test('non-web fullscreen helper stub is safe no-op', () async {
      expect(isWebFullscreen(), isFalse);
      expect(isWebFullscreenSupported(), isFalse);
      expect(await toggleWebFullscreen(), isFalse);
      final unsub = subscribeWebFullscreenChange((_) {});
      unsub();
    });
  });
}
