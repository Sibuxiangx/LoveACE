import '../../bridge/mygo_bridge.dart';
import '../../models/backend/uni_response.dart';
import '../../models/jwc/plan_completion_info.dart';
import '../web/web_api_client.dart';

class PlanService {
  PlanService() : _api = null;

  PlanService.web(WebApiClient api) : _api = api;

  final WebApiClient? _api;

  Future<UniResponse<PlanCompletionInfo>> getPlanCompletion({
    String? planId,
    bool forceRefresh = false,
  }) {
    final api = _api;
    if (api != null) {
      return api.getPlanCompletion(
        planId: planId,
        forceRefresh: forceRefresh,
      );
    }
    return readGo(
      'SmartData.PlanCompletion',
      (json) => PlanCompletionInfo.fromJson(json as Map<String, dynamic>),
      [planId],
    );
  }
}
