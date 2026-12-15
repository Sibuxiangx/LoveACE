import 'package:fluent_ui/fluent_ui.dart';
import 'package:flutter/services.dart';
import 'package:provider/provider.dart';
import 'package:qr_flutter/qr_flutter.dart';
import 'package:shared_preferences/shared_preferences.dart';

import '../../config/app_config.dart';
import '../../providers/auth_provider.dart';
import '../../services/web/web_fullscreen.dart';
import '../../services/web/web_reload.dart';

const String kSmartWebDisclaimerAckKey = 'smart_web_disclaimer_ack_v1';
const String kSmartWebUrl = 'https://class.loveace.top';

/// Keeps the child mounted at all times so scheduling state is never lost when
/// the viewport is too small or in portrait orientation.
class LandscapeRequiredGate extends StatelessWidget {
  const LandscapeRequiredGate({super.key, required this.child});

  final Widget child;

  @override
  Widget build(BuildContext context) {
    return LayoutBuilder(
      builder: (context, constraints) {
        final w = constraints.maxWidth;
        final h = constraints.maxHeight;
        final allowed = w > h && w >= 900 && h >= 560;
        return Stack(
          children: [
            Positioned.fill(
              child: IgnorePointer(
                ignoring: !allowed,
                child: Offstage(offstage: !allowed, child: child),
              ),
            ),
            if (!allowed) Positioned.fill(child: _buildBlocked(context, w, h)),
          ],
        );
      },
    );
  }

  Widget _buildBlocked(BuildContext context, double w, double h) {
    final theme = FluentTheme.of(context);
    final isDark = theme.brightness == Brightness.dark;
    final bg = isDark ? const Color(0xFF202020) : const Color(0xFFF3F3F3);
    final isPhoneBlock =
        w < 900 && h < 900 && (w < 560 || h < 560);
    return Container(
      color: bg,
      alignment: Alignment.center,
      padding: const EdgeInsets.all(24),
      child: SingleChildScrollView(
        child: ConstrainedBox(
          constraints: const BoxConstraints(maxWidth: 520),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Image.asset(
                'assets/images/logo.png',
                width: 72,
                height: 72,
                errorBuilder: (context, error, stackTrace) =>
                    Icon(FluentIcons.q_r_code, size: 64, color: theme.accentColor),
              ),
              const SizedBox(height: 20),
              Text(
                isPhoneBlock
                    ? '本工具仅支持平板横屏与电脑端使用'
                    : '请将平板旋转至横屏或加宽浏览器窗口（至少 900×560）以获得完整排课视野',
                textAlign: TextAlign.center,
                style: theme.typography.subtitle,
              ),
              if (isPhoneBlock) ...[
                const SizedBox(height: 12),
                Text(
                  '请在电脑或平板横屏浏览器打开 class.loveace.top，并用手机端 彩带小工具 扫码登录',
                  textAlign: TextAlign.center,
                  style: theme.typography.body?.copyWith(
                    color: theme.inactiveColor,
                  ),
                ),
                const SizedBox(height: 20),
                FilledButton(
                  onPressed: () async {
                    await Clipboard.setData(
                      const ClipboardData(text: kSmartWebUrl),
                    );
                    if (context.mounted) {
                      displayInfoBar(
                        context,
                        builder: (context, close) => InfoBar(
                          title: const Text('已复制网址'),
                          content: const Text(kSmartWebUrl),
                          severity: InfoBarSeverity.success,
                        ),
                      );
                    }
                  },
                  child: const Text('复制网址'),
                ),
              ],
            ],
          ),
        ),
      ),
    );
  }
}

/// First-use disclaimer. Returns true when the user acknowledged it.
Future<bool> showFirstUseNoticeDialog(
  BuildContext context, {
  bool requireCheck = false,
}) async {
  final result = await showDialog<bool>(
    context: context,
    barrierDismissible: !requireCheck,
    builder: (context) => _FirstUseNoticeDialog(requireCheck: requireCheck),
  );
  return result ?? false;
}

/// Ensures the first-use disclaimer has been acknowledged at least once.
Future<void> ensureFirstUseNoticeAcknowledged(BuildContext context) async {
  if (!AppConfig.isWeb) return;
  final prefs = await SharedPreferences.getInstance();
  if (prefs.getBool(kSmartWebDisclaimerAckKey) == true) return;
  if (!context.mounted) return;
  final ok = await showFirstUseNoticeDialog(context, requireCheck: true);
  if (ok) {
    await prefs.setBool(kSmartWebDisclaimerAckKey, true);
  }
}

class _FirstUseNoticeDialog extends StatefulWidget {
  const _FirstUseNoticeDialog({required this.requireCheck});

  final bool requireCheck;

  @override
  State<_FirstUseNoticeDialog> createState() => _FirstUseNoticeDialogState();
}

class _FirstUseNoticeDialogState extends State<_FirstUseNoticeDialog> {
  bool _checked = false;

  @override
  Widget build(BuildContext context) {
    final theme = FluentTheme.of(context);
    final canConfirm = !widget.requireCheck || _checked;
    return ContentDialog(
      constraints: const BoxConstraints(maxWidth: 560, maxHeight: 680),
      title: const Text('彩带小工具 | 智能排课 · 使用须知'),
      content: SingleChildScrollView(
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          mainAxisSize: MainAxisSize.min,
          children: [
            const InfoBar(
              isLong: true,
              title: Text('重要提示'),
              content: Text(
                '本工具仅用于【智能排课、冲突检测与模拟选课规划】，不是学校教务选课系统，无法为您自动选课或提交选课结果！',
              ),
              severity: InfoBarSeverity.warning,
            ),
            const SizedBox(height: 14),
            Text(
              '1. 正式选课开始后，请务必登录学校教务系统，按照「选课清单」手动完成选课与退课操作。',
              style: theme.typography.body,
            ),
            const SizedBox(height: 10),
            Text(
              '2. 必须通过手机端 彩带小工具 App 扫码授权登录，不提供网页输密码入口，防止引发学校网关拥堵。',
              style: theme.typography.body,
            ),
            const SizedBox(height: 10),
            Text(
              '3. 您的已排课表与选课清单会自动缓存至本地与服务端，即使学校服务后期拥堵，仍可在离线模式下查看。',
              style: theme.typography.body,
            ),
            const SizedBox(height: 16),
            if (widget.requireCheck)
              GestureDetector(
                behavior: HitTestBehavior.opaque,
                onTap: () => setState(() => _checked = !_checked),
                child: Row(
                  crossAxisAlignment: CrossAxisAlignment.center,
                  children: [
                    Checkbox(
                      checked: _checked,
                      onChanged: (v) => setState(() => _checked = v ?? false),
                    ),
                    const SizedBox(width: 8),
                    const Expanded(
                      child: Text(
                        '我已知晓本工具仅用于智能排课规划，不会代为完成正式选课',
                      ),
                    ),
                  ],
                ),
              ),
          ],
        ),
      ),
      actions: [
        FilledButton(
          onPressed: canConfirm ? () => Navigator.of(context).pop(true) : null,
          child: Text(widget.requireCheck ? '同意并继续' : '我知道了'),
        ),
      ],
    );
  }
}

/// Web QR login view with offline snapshot fallback.
class QrLoginView extends StatelessWidget {
  const QrLoginView({super.key});

  @override
  Widget build(BuildContext context) {
    return Consumer<AuthProvider>(
      builder: (context, auth, _) {
        final theme = FluentTheme.of(context);
        final isDark = theme.brightness == Brightness.dark;
        final qr = auth.qrSession;
        final qrReady =
            auth.status == SmartAuthStatus.qrReady &&
            qr != null &&
            !auth.qrExpired;

        return Container(
          color: isDark ? const Color(0xFF202020) : const Color(0xFFF3F3F3),
          child: Stack(
            children: [
              Center(
                child: SingleChildScrollView(
            padding: const EdgeInsets.all(24),
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: 480),
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  Image.asset(
                    'assets/images/logo.png',
                    width: 64,
                    height: 64,
                    errorBuilder: (context, error, stackTrace) => Icon(
                      FluentIcons.q_r_code,
                      size: 56,
                      color: theme.accentColor,
                    ),
                  ),
                  const SizedBox(height: 12),
                  Text(
                    '彩带小工具 | 智能排课',
                    style: theme.typography.title,
                    textAlign: TextAlign.center,
                  ),
                  const SizedBox(height: 6),
                  Text(
                    '仅支持平板横屏与电脑端 · 扫码安全登录',
                    style: theme.typography.caption?.copyWith(
                      color: theme.inactiveColor,
                    ),
                    textAlign: TextAlign.center,
                  ),
                  const SizedBox(height: 20),
                  Card(
                    child: Padding(
                      padding: const EdgeInsets.all(24),
                      child: Column(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          if (qrReady) ...[
                            Container(
                              padding: const EdgeInsets.all(12),
                              decoration: BoxDecoration(
                                color: Colors.white,
                                borderRadius: BorderRadius.circular(8),
                              ),
                              child: QrImageView(
                                data: qr.qrUri,
                                version: QrVersions.auto,
                                size: 200,
                                backgroundColor: Colors.white,
                              ),
                            ),
                            const SizedBox(height: 12),
                            Text(
                              '剩余 ${auth.qrCountdownSeconds} 秒',
                              style: theme.typography.caption?.copyWith(
                                color: auth.qrCountdownSeconds <= 30
                                    ? Colors.red
                                    : theme.inactiveColor,
                              ),
                            ),
                          ] else if (auth.status == SmartAuthStatus.qrLoading ||
                              auth.status == SmartAuthStatus.checking) ...[
                            const SizedBox(
                              width: 48,
                              height: 48,
                              child: ProgressRing(strokeWidth: 4),
                            ),
                            const SizedBox(height: 12),
                            Text(
                              auth.status == SmartAuthStatus.checking
                                  ? '正在恢复登录状态...'
                                  : '正在获取二维码...',
                              style: theme.typography.body,
                            ),
                          ] else ...[
                            Icon(
                              auth.qrExpired
                                  ? FluentIcons.q_r_code
                                  : FluentIcons.warning,
                              size: 48,
                              color: auth.qrExpired
                                  ? theme.inactiveColor
                                  : Colors.orange,
                            ),
                            const SizedBox(height: 12),
                            Text(
                              auth.qrExpired
                                  ? '二维码已过期，请刷新二维码'
                                  : (auth.authError ?? '暂时无法获取二维码'),
                              textAlign: TextAlign.center,
                              style: theme.typography.body,
                            ),
                          ],
                          const SizedBox(height: 12),
                          Text(
                            '打开手机端 彩带小工具 → 更多 → 智能排课 → 扫描二维码授权登录',
                            textAlign: TextAlign.center,
                            style: theme.typography.caption?.copyWith(
                              color: theme.inactiveColor,
                            ),
                          ),
                          if (auth.qrExpired ||
                              auth.status == SmartAuthStatus.unauthenticated ||
                              auth.authError != null) ...[
                            const SizedBox(height: 12),
                            Button(
                              onPressed: auth.refreshQrSession,
                              child: const Text('刷新二维码'),
                            ),
                          ],
                        ],
                      ),
                    ),
                  ),
                  if (auth.hasOfflineSnapshot) ...[
                    const SizedBox(height: 16),
                    FilledButton(
                      onPressed: auth.enterOfflineSnapshotMode,
                      child: const Padding(
                        padding: EdgeInsets.symmetric(vertical: 4),
                        child: Text(
                          '学校服务拥堵 / 暂不扫码？查看本地缓存课表与选课清单（离线只读）',
                          textAlign: TextAlign.center,
                        ),
                      ),
                    ),
                  ],
                ],
              ),
            ),
          ),
        ),
              const Positioned(
                top: 16,
                right: 16,
                child: _WebFullscreenToggleButton(),
              ),
            ],
          ),
        );
      },
    );
  }
}

/// Blocking overlay shown when the web build is older than the minimum version.
class ForceUpdateOverlay extends StatelessWidget {
  const ForceUpdateOverlay({super.key});

  @override
  Widget build(BuildContext context) {
    return Consumer<AuthProvider>(
      builder: (context, auth, _) {
        if (!auth.forceUpdateRequired) return const SizedBox.shrink();
        final theme = FluentTheme.of(context);
        final isDark = theme.brightness == Brightness.dark;
        return Positioned.fill(
          child: Container(
            color: isDark
                ? const Color(0xEE000000)
                : const Color(0xCCFFFFFF),
            alignment: Alignment.center,
            child: ConstrainedBox(
              constraints: const BoxConstraints(maxWidth: 460),
              child: Card(
                child: Padding(
                  padding: const EdgeInsets.all(24),
                  child: Column(
                    mainAxisSize: MainAxisSize.min,
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      Text(
                        '需要更新',
                        style: theme.typography.subtitle,
                      ),
                      const SizedBox(height: 12),
                      Text(
                        '当前网页版本过旧（当前 ${AppConfig.webVersion}，最低要求 ${auth.minWebVersion}），请立即更新（本地排课草稿已安全保留）',
                        style: theme.typography.body,
                      ),
                      const SizedBox(height: 20),
                      FilledButton(
                        onPressed: reloadWebPage,
                        child: const Text('立即更新'),
                      ),
                    ],
                  ),
                ),
              ),
            ),
          ),
        );
      },
    );
  }
}

class _WebFullscreenToggleButton extends StatefulWidget {
  const _WebFullscreenToggleButton();

  @override
  State<_WebFullscreenToggleButton> createState() =>
      _WebFullscreenToggleButtonState();
}

class _WebFullscreenToggleButtonState
    extends State<_WebFullscreenToggleButton> {
  bool _isFullscreen = false;
  void Function()? _unsubscribe;

  @override
  void initState() {
    super.initState();
    _isFullscreen = isWebFullscreen();
    _unsubscribe = subscribeWebFullscreenChange((fs) {
      if (!mounted) return;
      setState(() => _isFullscreen = fs);
    });
  }

  @override
  void dispose() {
    _unsubscribe?.call();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Button(
      onPressed: () async {
        await toggleWebFullscreen();
        if (mounted) {
          setState(() => _isFullscreen = isWebFullscreen());
        }
      },
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(
            _isFullscreen
                ? FluentIcons.back_to_window
                : FluentIcons.full_screen,
            size: 14,
          ),
          const SizedBox(width: 6),
          Text(_isFullscreen ? '退出全屏' : '全屏'),
        ],
      ),
    );
  }
}
