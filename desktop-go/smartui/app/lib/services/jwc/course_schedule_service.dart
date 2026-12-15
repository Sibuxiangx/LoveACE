import '../../bridge/mygo_bridge.dart';
import '../../models/backend/uni_response.dart';
import '../logger_service.dart';
import '../web/web_api_client.dart';
import '../web/web_idb_store.dart';
import '../../models/jwc/course_schedule_record.dart';
import '../../models/jwc/term_item.dart';

class ScheduleTermItem {
  final String termCode;
  final String termName;
  final bool isSelected;

  ScheduleTermItem({
    required this.termCode,
    required this.termName,
    this.isSelected = false,
  });
}

class CourseOfferings {
  CourseOfferings({
    required this.fetchedAt,
    required this.records,
    this.stale = false,
    this.capacityMayBeStale = false,
    this.manualOnly = false,
  });

  final DateTime fetchedAt;
  final List<CourseScheduleRecord> records;
  final bool stale;
  final bool capacityMayBeStale;
  final bool manualOnly;

  factory CourseOfferings.fromJson(Map<String, dynamic> json) {
    return CourseOfferings(
      fetchedAt: DateTime.fromMillisecondsSinceEpoch(
        (json['fetched_at'] as num).toInt(),
      ),
      records: jsonList(json['records'])
          .map(CourseScheduleRecord.fromJson)
          .toList(),
    );
  }
}

class CourseScheduleService {
  CourseScheduleService() : _api = null, _idb = null;

  CourseScheduleService.web(WebApiClient api, WebIdbStore idb)
    : _api = api,
      _idb = idb;

  final WebApiClient? _api;
  final WebIdbStore? _idb;

  bool get _isWeb => _api != null;

  Future<UniResponse<List<ScheduleTermItem>>> getScheduleTerms() async {
    if (!_isWeb) {
      return readGo('SmartData.ScheduleTerms', (json) {
        return jsonList(json).map(TermItem.fromJson).map((term) {
          return ScheduleTermItem(
            termCode: term.termCode,
            termName: term.termName,
            isSelected: term.isCurrent,
          );
        }).toList();
      });
    }
    final response = await _api!.getBootstrap();
    if (!response.success || response.data == null) {
      return UniResponse.failure(
        response.error ?? response.message,
        message: response.message,
      );
    }
    final terms = response.data!.terms
        .map(
          (term) => ScheduleTermItem(
            termCode: term.termCode,
            termName: term.termName,
            isSelected: term.isCurrent,
          ),
        )
        .toList();
    return UniResponse.success(terms);
  }

  Future<UniResponse<CourseOfferings>> queryAllCoursesForTerm({
    required String termCode,
    bool forceRefresh = false,
  }) async {
    if (!_isWeb) {
      return readGo(
        'SmartData.CourseSchedule',
        (json) => CourseOfferings.fromJson(json as Map<String, dynamic>),
        [termCode, forceRefresh],
      );
    }

    final api = _api!;
    final idb = _idb!;
    CachedOfferings? cached;
    try {
      final loaded = await idb.loadOfferings(termCode);
      if (loaded != null && loaded.records.isNotEmpty) {
        cached = loaded;
      }
    } catch (e) {
      LoggerService.warning('读取本地开课缓存失败', error: e);
    }

    try {
      final response = await api.getOfferings(
        termCode,
        forceRefresh: forceRefresh,
        ifNoneMatch: forceRefresh ? null : cached?.etag,
      );

      if (!response.success || response.data == null) {
        if (cached != null) {
          return UniResponse.success(
            CourseOfferings(
              fetchedAt: cached.fetchedAt,
              records: cached.records,
              stale: true,
              capacityMayBeStale: true,
              manualOnly: true,
            ),
            message: '使用本地缓存',
          );
        }
        return UniResponse.failure(
          response.error ?? response.message,
          message: response.message,
          retryable: response.retryable,
        );
      }

      final result = response.data!;
      if (result.notModified) {
        if (cached != null) {
          return UniResponse.success(
            CourseOfferings(
              fetchedAt: cached.fetchedAt,
              records: cached.records,
              stale: true,
              capacityMayBeStale: true,
              manualOnly: true,
            ),
          );
        }
        final retry = await api.getOfferings(termCode, forceRefresh: false);
        if (retry.success &&
            retry.data != null &&
            !retry.data!.notModified) {
          final fresh = retry.data!;
          final fetchedAt = fresh.fetchedAt ?? DateTime.now();
          if (fresh.records.isNotEmpty) {
            try {
              await idb.saveOfferings(
                termCode,
                fetchedAt: fetchedAt,
                etag: fresh.etag,
                records: fresh.records,
              );
            } catch (e) {
              LoggerService.warning('写入本地开课缓存失败', error: e);
            }
          }
          return UniResponse.success(
            CourseOfferings(
              fetchedAt: fetchedAt,
              records: fresh.records,
              stale: fresh.stale,
              capacityMayBeStale: fresh.capacityMayBeStale || fresh.stale,
              manualOnly: fresh.manualOnly,
            ),
          );
        }
        return UniResponse.failure(
          retry.error ?? retry.message,
          message: retry.message,
        );
      }

      final fetchedAt = result.fetchedAt ?? DateTime.now();
      if (result.records.isNotEmpty) {
        try {
          await idb.saveOfferings(
            termCode,
            fetchedAt: fetchedAt,
            etag: result.etag,
            records: result.records,
          );
        } catch (e) {
          LoggerService.warning('写入本地开课缓存失败', error: e);
        }
      }
      return UniResponse.success(
        CourseOfferings(
          fetchedAt: fetchedAt,
          records: result.records,
          stale: result.stale,
          capacityMayBeStale: result.capacityMayBeStale || result.stale,
          manualOnly: result.manualOnly,
        ),
      );
    } catch (e) {
      LoggerService.error('获取开课数据失败', error: e);
      if (cached != null) {
        return UniResponse.success(
          CourseOfferings(
            fetchedAt: cached.fetchedAt,
            records: cached.records,
            stale: true,
            capacityMayBeStale: true,
            manualOnly: true,
          ),
          message: '使用本地缓存',
        );
      }
      return UniResponse.failure(
        e.toString(),
        message: '获取开课数据失败',
        retryable: true,
      );
    }
  }

  Future<void> saveDraft({
    required String termCode,
    required List<CourseScheduleRecord> added,
    required List<String> removed,
  }) async {
    if (_isWeb) {
      return;
    }
    try {
      await callGo('SmartData.SaveDraft', [
        termCode,
        [for (final record in added) record.toJson()],
        removed,
      ]);
    } on BridgeException catch (e) {
      LoggerService.error('保存模拟选课失败', error: e.message);
    }
  }

  Future<Map<String, int>> getPopularity(String termCode) async {
    final api = _api;
    if (api == null) return const {};
    try {
      return await api.getPopularity(termCode);
    } catch (e) {
      LoggerService.warning('获取课程热度失败', error: e);
      return const {};
    }
  }

  Future<SmartDraftData?> loadCloudDraft(String termCode) async {
    final api = _api;
    if (api == null) return null;
    try {
      final response = await api.getDraft(termCode);
      if (response.success && response.data != null) {
        final draft = response.data!;
        if (draft.termCode.isEmpty) return null;
        return draft;
      }
    } catch (e) {
      LoggerService.warning('读取云端草稿失败', error: e);
    }
    return null;
  }

  Future<void> saveCloudDraft(SmartDraftData draft) async {
    final api = _api;
    if (api == null) return;
    try {
      await api.putDraft(draft);
    } catch (e) {
      LoggerService.warning('保存云端草稿失败', error: e);
    }
  }
}
