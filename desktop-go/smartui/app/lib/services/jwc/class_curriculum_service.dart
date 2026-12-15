import '../../bridge/mygo_bridge.dart';
import '../../models/backend/uni_response.dart';
import '../../models/jwc/course_schedule_record.dart';
import '../../models/jwc/term_item.dart';
import '../web/web_api_client.dart';

class ClassCurriculumOption {
  final String code;
  final String name;

  ClassCurriculumOption({required this.code, required this.name});

  factory ClassCurriculumOption.fromJson(Map<String, dynamic> json) {
    return ClassCurriculumOption(
      code: json['code'] as String,
      name: json['name'] as String,
    );
  }
}

class ClassCurriculumClassOption {
  final String planCode;
  final String classCode;
  final String className;
  final String? departmentName;
  final String? subjectName;

  ClassCurriculumClassOption({
    required this.planCode,
    required this.classCode,
    required this.className,
    this.departmentName,
    this.subjectName,
  });

  factory ClassCurriculumClassOption.fromJson(Map<String, dynamic> json) {
    return ClassCurriculumClassOption(
      planCode: json['plan_code'] as String,
      classCode: json['class_code'] as String,
      className: json['class_name'] as String,
      departmentName: json['department_name'] as String?,
      subjectName: json['subject_name'] as String?,
    );
  }
}

class ClassCurriculumService {
  ClassCurriculumService() : _api = null;

  ClassCurriculumService.web(WebApiClient api) : _api = api;

  final WebApiClient? _api;

  Future<UniResponse<List<TermItem>>> getTerms() {
    final api = _api;
    if (api != null) return api.getClassTerms();
    return readGo(
      'SmartData.ClassTerms',
      (json) => jsonList(json).map(TermItem.fromJson).toList(),
    );
  }

  Future<UniResponse<List<ClassCurriculumOption>>> getDepartments() async {
    final api = _api;
    if (api == null) {
      return readGo(
        'SmartData.Departments',
        (json) => jsonList(json).map(ClassCurriculumOption.fromJson).toList(),
      );
    }
    final response = await api.getDepartments();
    return _mapOptions(response);
  }

  Future<UniResponse<List<ClassCurriculumOption>>> getSubjects({
    required String departmentCode,
  }) async {
    final api = _api;
    if (api == null) {
      return readGo(
        'SmartData.Subjects',
        (json) => jsonList(json).map(ClassCurriculumOption.fromJson).toList(),
        [departmentCode],
      );
    }
    final response = await api.getSubjects(departmentCode);
    return _mapOptions(response);
  }

  Future<UniResponse<List<ClassCurriculumClassOption>>> queryClasses({
    required String planCode,
    required String departmentCode,
    String? subjectCode,
  }) async {
    final api = _api;
    if (api == null) {
      return readGo(
        'SmartData.Classes',
        (json) => jsonList(json).map(ClassCurriculumClassOption.fromJson).toList(),
        [planCode, departmentCode, subjectCode],
      );
    }
    final response = await api.queryClasses(
      planCode,
      departmentCode,
      subjectCode,
    );
    if (!response.success || response.data == null) {
      return UniResponse.failure(
        response.error ?? response.message,
        message: response.message,
        retryable: response.retryable,
      );
    }
    return UniResponse.success(
      response.data!.map(ClassCurriculumClassOption.fromJson).toList(),
    );
  }

  Future<UniResponse<List<CourseScheduleRecord>>> queryClassCurriculum({
    required String planCode,
    required String classCode,
  }) async {
    final api = _api;
    if (api == null) {
      return readGo(
        'SmartData.ClassCurriculum',
        (json) => jsonList(json).map(CourseScheduleRecord.fromJson).toList(),
        [planCode, classCode],
      );
    }
    final response = await api.queryClassCurriculum(planCode, classCode);
    if (!response.success || response.data == null) {
      return UniResponse.failure(
        response.error ?? response.message,
        message: response.message,
        retryable: response.retryable,
      );
    }
    return UniResponse.success(
      response.data!.map(CourseScheduleRecord.fromJson).toList(),
    );
  }

  UniResponse<List<ClassCurriculumOption>> _mapOptions(
    UniResponse<List<Map<String, dynamic>>> response,
  ) {
    if (!response.success || response.data == null) {
      return UniResponse.failure(
        response.error ?? response.message,
        message: response.message,
        retryable: response.retryable,
      );
    }
    return UniResponse.success(
      response.data!.map(ClassCurriculumOption.fromJson).toList(),
    );
  }
}
