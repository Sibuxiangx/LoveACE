import '../web/web_api_client.dart';
import '../web/web_idb_store.dart';
import 'class_curriculum_service.dart';
import 'course_schedule_service.dart';
import 'plan_service.dart';
import 'student_schedule_service.dart';

class JWCService {
  JWCService()
    : classCurriculum = ClassCurriculumService(),
      courseSchedule = CourseScheduleService(),
      plan = PlanService(),
      studentSchedule = StudentScheduleService();

  JWCService.web(WebApiClient api, WebIdbStore idb)
    : classCurriculum = ClassCurriculumService.web(api),
      courseSchedule = CourseScheduleService.web(api, idb),
      plan = PlanService.web(api),
      studentSchedule = StudentScheduleService.web(api, idb);

  final ClassCurriculumService classCurriculum;
  final CourseScheduleService courseSchedule;
  final PlanService plan;
  final StudentScheduleService studentSchedule;
}
