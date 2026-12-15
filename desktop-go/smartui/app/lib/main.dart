import 'package:fluent_ui/fluent_ui.dart';
import 'package:provider/provider.dart';

import 'bridge/mygo_bridge.dart';
import 'config/app_config.dart';
import 'providers/auth_provider.dart';
import 'providers/smart_course_selection_provider.dart';
import 'services/jwc/jwc_service.dart';
import 'services/web/web_api_client.dart';
import 'services/web/web_idb_store.dart';
import 'winui/screens/winui_smart_course_selection_page.dart';
import 'winui/widgets/smart_web_overlays.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  if (AppConfig.isWeb) {
    final idb = WebIdbStore();
    final api = WebApiClient();
    runApp(SmartCourseApp.web(api: api, idb: idb));
    return;
  }
  final userId = await callGo('SmartData.UserID') as String? ?? '';
  runApp(SmartCourseApp(userId: userId));
}

class SmartCourseApp extends StatelessWidget {
  const SmartCourseApp({super.key, required this.userId})
    : _api = null,
      _idb = null;

  const SmartCourseApp.web({
    super.key,
    required WebApiClient api,
    required WebIdbStore idb,
  }) : userId = '',
       _api = api,
       _idb = idb;

  final String userId;
  final WebApiClient? _api;
  final WebIdbStore? _idb;

  @override
  Widget build(BuildContext context) {
    final isWeb = AppConfig.isWeb && _api != null && _idb != null;
    return MultiProvider(
      providers: [
        ChangeNotifierProvider<AuthProvider>(
          create: (_) => isWeb
              ? AuthProvider.web(api: _api, idb: _idb)
              : AuthProvider(userId),
        ),
        ChangeNotifierProvider<SmartCourseSelectionProvider>(
          create: (_) => isWeb
              ? SmartCourseSelectionProvider(
                  JWCService.web(_api, _idb),
                  webIdb: _idb,
                )
              : SmartCourseSelectionProvider(JWCService()),
        ),
      ],
      child: FluentApp(
        title: isWeb ? '彩带小工具 | 智能排课' : '智能排课',
        debugShowCheckedModeBanner: false,
        themeMode: ThemeMode.system,
        theme: FluentThemeData(fontFamily: 'MiSans'),
        darkTheme: FluentThemeData(
          brightness: Brightness.dark,
          fontFamily: 'MiSans',
        ),
        home: isWeb
            ? const _WebRoot()
            : const WinUISmartCourseSelectionPage(),
      ),
    );
  }
}

class _WebRoot extends StatelessWidget {
  const _WebRoot();

  @override
  Widget build(BuildContext context) {
    return LandscapeRequiredGate(
      child: Stack(
        children: [
          Positioned.fill(
            child: Consumer<AuthProvider>(
              builder: (context, auth, _) {
                final canUseApp =
                    auth.status == SmartAuthStatus.authenticated ||
                    auth.status == SmartAuthStatus.offlineSnapshot;
                if (canUseApp) {
                  return const WinUISmartCourseSelectionPage();
                }
                return const QrLoginView();
              },
            ),
          ),
          const ForceUpdateOverlay(),
        ],
      ),
    );
  }
}
