import '../../bridge/mygo_bridge.dart';
import '../../models/backend/uni_response.dart';
import '../../models/jwc/student_schedule.dart';
import '../logger_service.dart';
import '../web/web_api_client.dart';
import '../web/web_idb_store.dart';

class StudentScheduleService {
  StudentScheduleService() : _api = null, _idb = null;

  StudentScheduleService.web(WebApiClient api, WebIdbStore idb)
    : _api = api,
      _idb = idb;

  final WebApiClient? _api;
  final WebIdbStore? _idb;

  Future<UniResponse<StudentScheduleResponse>> getStudentSchedule(
    String termCode,
  ) async {
    if (_api == null) {
      return readGo(
        'SmartData.StudentSchedule',
        (json) => StudentScheduleResponse.fromJson(json as Map<String, dynamic>),
        [termCode],
      );
    }

    final api = _api!;
    final idb = _idb!;

    try {
      final response = await api.getStudentSchedule(termCode);
      if (response.success && response.data != null) {
        final schedule = response.data!.response;
        try {
          final userId = (api.userId ?? '').isNotEmpty
              ? api.userId!
              : (await idb.loadUserSnapshot('', termCode))?.userId ?? '';
          WebUserSnapshot? existing;
          if (userId.isNotEmpty) {
            existing = await idb.loadUserSnapshot(userId, termCode);
          }
          final key = '${userId}_$termCode';
          await idb.saveUserSnapshot(
            WebUserSnapshot(
              key: key,
              userId: userId,
              termCode: termCode,
              accountMasked:
                  api.accountMasked ?? existing?.accountMasked ?? '',
              planId: existing?.planId,
              planCompletion: existing?.planCompletion,
              studentSchedule: schedule.toJson(),
              addedKeys: existing?.addedKeys ?? const [],
              removedKeys: existing?.removedKeys ?? const [],
              usingClassCurriculum:
                  existing?.usingClassCurriculum ?? false,
              classCurriculumName: existing?.classCurriculumName,
              classCurriculumCourses:
                  existing?.classCurriculumCourses ?? const [],
              baseScheduleSnapshot:
                  existing?.baseScheduleSnapshot ?? const [],
              updatedAtMs: DateTime.now().millisecondsSinceEpoch,
            ),
          );
        } catch (e) {
          LoggerService.warning('保存课表快照失败', error: e);
        }
        return UniResponse.success(schedule);
      }
      return _cachedOrFailure(
        idb,
        api,
        termCode,
        response.error ?? response.message,
      );
    } catch (e) {
      LoggerService.error('获取学生课表失败', error: e);
      return _cachedOrFailure(idb, api, termCode, e.toString());
    }
  }

  Future<UniResponse<StudentScheduleResponse>> _cachedOrFailure(
    WebIdbStore idb,
    WebApiClient api,
    String termCode,
    String error,
  ) async {
    try {
      WebUserSnapshot? snapshot;
      if ((api.userId ?? '').isNotEmpty) {
        snapshot = await idb.loadUserSnapshot(api.userId!, termCode);
      }
      snapshot ??= await idb.loadLatestSnapshot();
      if (snapshot != null &&
          snapshot.termCode == termCode &&
          snapshot.studentSchedule != null) {
        final schedule = StudentScheduleResponse.fromJson(
          Map<String, dynamic>.from(snapshot.studentSchedule!),
        );
        return UniResponse.success(schedule, message: '使用离线课表');
      }
    } catch (e) {
      LoggerService.warning('读取离线课表失败', error: e);
    }
    return UniResponse.failure(error, message: '获取学生课表失败', retryable: true);
  }
}
