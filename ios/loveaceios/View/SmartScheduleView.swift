import SwiftUI
import UIKit
import VisionKit

/// 智能排课：通过网页端二维码 + 端到端加密凭据授权电脑端登录。
struct SmartScheduleView: View {
    @Environment(AuthViewModel.self) private var authVM
    @Environment(\.inNavigationStack) private var inNavigationStack
    @State private var vm = SmartScheduleViewModel()

    @State private var showScanner = false
    @State private var showConfirm = false
    @State private var showSuccessAlert = false
    @State private var copiedHint = false
    @State private var captchaAnswer = ""

    private static let primaryURL = "https://class.loveace.top"
    private static let backupURL = "https://class.linota.cn"

    @ViewBuilder
    private var bodyContent: some View {
        if inNavigationStack {
            page
        } else {
            NavigationStack { page }
        }
    }

    var body: some View {
        bodyContent
    }

    private var page: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 20) {
                headerCard
                actionCard
                if let success = vm.successMessage {
                    feedbackCard(text: success, icon: "checkmark.seal.fill", tint: .green)
                }
                if let error = vm.errorMessage {
                    feedbackCard(text: error, icon: "exclamationmark.triangle.fill", tint: .orange)
                }
                explanationSection
            }
            .readableWidth(680)
            .padding()
        }
        .background(Color(.systemGroupedBackground))
        .navigationTitle("智能排课")
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $showScanner) {
            SmartScheduleScanSheet { code in
                showScanner = false
                handleScannedCode(code)
            }
        }
        .alert("确认扫码授权？", isPresented: $showConfirm) {
            Button("取消", role: .cancel) { vm.cancelAuthorization() }
            Button("确认授权") { confirmAuthorization() }
        } message: {
            Text("将使用当前登录账号\(maskedAccount)的凭据加密后提交至彩带小工具智能排课网页端，仅用于本次登录授权。请确认是在您本人电脑上发起的二维码。")
        }
        .sheet(item: captchaBinding) { captcha in
            SmartScheduleCaptchaSheet(
                challenge: captcha,
                answer: $captchaAnswer,
                isProcessing: vm.isProcessing,
                errorMessage: vm.errorMessage,
                onSubmit: { submitCaptcha() },
                onCancel: {
                    vm.captcha = nil
                    captchaAnswer = ""
                    vm.cancelAuthorization()
                }
            )
        }
        .alert("授权成功", isPresented: $showSuccessAlert) {
            Button("好", role: .cancel) {}
        } message: {
            Text(vm.successMessage ?? "已在电脑端登录彩带小工具智能排课")
        }
        .onChange(of: vm.successMessage) { _, newValue in
            if newValue != nil { showSuccessAlert = true }
        }
    }

    // MARK: - Cards

    private var headerCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 12) {
                Image(systemName: "calendar.badge.plus")
                    .font(.system(size: 28))
                    .foregroundStyle(Color.indigo.gradient)
                    .frame(width: 40, height: 40)
                VStack(alignment: .leading, spacing: 2) {
                    Text("彩带小工具 | 智能排课")
                        .font(.title3.bold())
                    Text("智能排课 · 冲突检测 · 选课模拟")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                }
            }
            Divider()
            VStack(alignment: .leading, spacing: 6) {
                HStack(spacing: 8) {
                    Text("主站")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    Text(Self.primaryURL)
                        .font(.subheadline.monospaced())
                        .textSelection(.enabled)
                    GlassBadge(text: "推荐", tint: .indigo)
                }
                HStack(spacing: 8) {
                    Text("备用节点")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    Text(Self.backupURL)
                        .font(.subheadline.monospaced())
                        .foregroundStyle(.secondary)
                        .textSelection(.enabled)
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(16)
        .glassCard()
    }

    private var actionCard: some View {
        VStack(spacing: 12) {
            Button {
                vm.resetFeedback()
                showScanner = true
            } label: {
                HStack(spacing: 10) {
                    if vm.isProcessing {
                        ProgressView().tint(.white)
                    } else {
                        Image(systemName: "qrcode.viewfinder")
                            .font(.title3)
                    }
                    Text(vm.isProcessing ? "正在处理…" : "扫描网页端二维码授权登录")
                        .fontWeight(.semibold)
                    Spacer()
                    if !vm.isProcessing {
                        Image(systemName: "chevron.right")
                            .font(.footnote)
                            .opacity(0.7)
                    }
                }
                .padding(.horizontal, 16)
                .frame(maxWidth: .infinity, minHeight: 50)
            }
            .compatGlassProminentButtonStyle()
            .tint(.indigo)
            .disabled(vm.isProcessing)

            HStack(spacing: 12) {
                Button {
                    UIPasteboard.general.string = Self.primaryURL
                    copiedHint = true
                    DispatchQueue.main.asyncAfter(deadline: .now() + 2) {
                        copiedHint = false
                    }
                } label: {
                    Label(copiedHint ? "已复制" : "复制主站网址", systemImage: copiedHint ? "checkmark" : "doc.on.doc")
                        .frame(maxWidth: .infinity)
                }
                .buttonStyle(.bordered)
                .tint(.indigo)

                Button {
                    if let url = URL(string: Self.primaryURL) {
                        UIApplication.shared.open(url)
                    }
                } label: {
                    Label("在 Safari 中打开", systemImage: "safari")
                        .frame(maxWidth: .infinity)
                }
                .buttonStyle(.bordered)
                .tint(.indigo)
            }
        }
        .padding(16)
        .glassCard()
    }

    private func feedbackCard(text: String, icon: String, tint: Color) -> some View {
        HStack(alignment: .top, spacing: 10) {
            Image(systemName: icon)
                .foregroundStyle(tint)
            Text(text)
                .font(.subheadline)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(14)
        .glassCard(tint: tint.opacity(0.15))
    }

    private var explanationSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            GlassSectionHeader(title: "使用说明", icon: "info.circle")
            explanationRow(
                index: 1,
                icon: "desktopcomputer",
                text: "仅支持电脑与平板（横屏）浏览器打开，不支持手机端直接打开排课网页"
            )
            explanationRow(
                index: 2,
                icon: "checklist",
                text: "本工具仅提供智能排课、冲突检测与选课模拟，无法代您提交选课；正式选课请按「选课清单」在教务系统手动完成"
            )
            explanationRow(
                index: 3,
                icon: "externaldrive.fill",
                text: "支持课表与排课方案缓存，学校服务拥堵时仍可离线查看"
            )
            explanationRow(
                index: 4,
                icon: "lock.shield.fill",
                text: "网页端仅支持手机端「彩带小工具」扫码授权登录，防止密码误输引发学校拥堵"
            )
        }
    }

    private func explanationRow(index: Int, icon: String, text: String) -> some View {
        HStack(alignment: .top, spacing: 12) {
            Image(systemName: icon)
                .font(.title3)
                .foregroundStyle(Color.indigo.gradient)
                .frame(width: 28)
            VStack(alignment: .leading, spacing: 4) {
                Text("说明 \(index)")
                    .font(.caption)
                    .foregroundStyle(.secondary)
                Text(text)
                    .font(.subheadline)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 0)
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .glassCard()
    }

    // MARK: - Helpers

    private var captchaBinding: Binding<SmartQRCaptchaChallenge?> {
        Binding(
            get: { vm.captcha },
            set: { newValue in
                vm.captcha = newValue
                if newValue == nil { captchaAnswer = "" }
            }
        )
    }

    private var maskedAccount: String {
        guard let credentials = authVM.getActiveCredentials() else { return "" }
        let id = credentials.userId
        guard id.count > 4 else { return " \(id) " }
        let prefix = id.prefix(2)
        let suffix = id.suffix(2)
        return " \(prefix)****\(suffix) "
    }

    private func handleScannedCode(_ code: String) {
        Task {
            try? await Task.sleep(for: .milliseconds(250))
            let ok = await vm.verifyQRCode(code)
            if ok { showConfirm = true }
        }
    }

    private func confirmAuthorization() {
        guard let credentials = authVM.getActiveCredentials() else {
            vm.errorMessage = "未找到已保存的登录凭据，请先重新登录彩带小工具后再试"
            return
        }
        Task {
            await vm.confirmAuthorization(credentials: credentials)
            if vm.captcha != nil {
                captchaAnswer = ""
            }
        }
    }

    private func submitCaptcha() {
        guard let credentials = authVM.getActiveCredentials() else {
            vm.errorMessage = "未找到已保存的登录凭据，请先重新登录彩带小工具后再试"
            return
        }
        let answer = captchaAnswer
        Task {
            await vm.submitCaptcha(answer: answer, credentials: credentials)
            if vm.captcha == nil && vm.successMessage != nil {
                captchaAnswer = ""
            }
        }
    }
}

// MARK: - Scan Sheet

private struct SmartScheduleScanSheet: View {
    let onScanned: (String) -> Void
    @Environment(\.dismiss) private var dismiss
    @State private var cameraStatus: CameraPermissionStatus = .checking
    @State private var manualMode = false
    @State private var manualText = ""

    var body: some View {
        NavigationStack {
            Group {
                if manualMode {
                    manualPasteView
                } else {
                    switch cameraStatus {
                    case .checking:
                        ProgressView("正在准备相机…")
                    case .authorized:
                        scannerView
                    case .denied:
                        cameraDeniedView
                    case .unsupported:
                        manualPasteView
                    }
                }
            }
            .navigationTitle("扫码授权登录")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("取消") { dismiss() }
                }
            }
            .task {
                cameraStatus = await CameraPermissionHelper.resolveAndRequestIfNeeded()
            }
        }
    }

    private var cameraDeniedView: some View {
        VStack(spacing: 20) {
            Image(systemName: "camera.fill")
                .font(.system(size: 52))
                .foregroundStyle(Color.indigo.gradient)
                .padding(.top, 32)
            Text("需要相机权限")
                .font(.title3.bold())
            Text("请在系统设置中允许「彩带小工具」使用相机，用于扫描电脑网页端的智能排课二维码。")
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 24)
            Button {
                if let url = URL(string: UIApplication.openSettingsURLString) {
                    UIApplication.shared.open(url)
                }
            } label: {
                Text("前往系统设置开启")
                    .fontWeight(.semibold)
                    .frame(maxWidth: .infinity)
                    .frame(height: 48)
            }
            .compatGlassProminentButtonStyle()
            .tint(.indigo)
            .padding(.horizontal, 24)
            Button("改为手动粘贴链接") {
                manualMode = true
            }
            .font(.subheadline)
            Spacer()
        }
    }

    private var scannerView: some View {
        ZStack(alignment: .bottom) {
            QRScannerView { code in
                onScanned(code)
                dismiss()
            }
            .ignoresSafeArea()

            VStack(spacing: 12) {
                Text("将电脑网页端显示的二维码对准取景框")
                    .font(.subheadline)
                    .foregroundStyle(.white)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 8)
                    .background(.black.opacity(0.55), in: .capsule)
                Button {
                    manualMode = true
                } label: {
                    Label("改为手动粘贴链接", systemImage: "doc.on.clipboard")
                        .font(.footnote.weight(.semibold))
                        .padding(.horizontal, 14)
                        .padding(.vertical, 8)
                        .foregroundStyle(.white)
                        .background(.black.opacity(0.55), in: .capsule)
                }
            }
            .padding(.bottom, 48)
        }
    }

    private var manualPasteView: some View {
        VStack(spacing: 20) {
            Image(systemName: "qrcode.viewfinder")
                .font(.system(size: 56))
                .foregroundStyle(Color.indigo.gradient)
                .padding(.top, 32)
            Text("手动粘贴二维码链接")
                .font(.title3.bold())
            Text(cameraStatus == .authorized
                 ? "请粘贴电脑网页端二维码下方或复制出的授权链接（loveace://auth/qr?...）"
                 : "请粘贴电脑网页端二维码包含的授权链接（loveace://auth/qr?...）")
                .font(.caption)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 24)
            TextField("loveace://auth/qr?...", text: $manualText, axis: .vertical)
                .textFieldStyle(.roundedBorder)
                .lineLimit(3...5)
                .autocorrectionDisabled()
                .textInputAutocapitalization(.never)
                .padding(.horizontal, 24)
            Button {
                let code = manualText.trimmingCharacters(in: .whitespacesAndNewlines)
                guard !code.isEmpty else { return }
                onScanned(code)
                dismiss()
            } label: {
                Text("校验并继续")
                    .fontWeight(.semibold)
                    .frame(maxWidth: .infinity)
                    .frame(height: 48)
            }
            .compatGlassProminentButtonStyle()
            .tint(.indigo)
            .disabled(manualText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            .padding(.horizontal, 24)
            if cameraStatus == .authorized {
                Button("返回扫码") { manualMode = false }
                    .font(.subheadline)
            }
            Spacer()
        }
    }
}

// MARK: - Captcha Sheet

private struct SmartScheduleCaptchaSheet: View {
    let challenge: SmartQRCaptchaChallenge
    @Binding var answer: String
    let isProcessing: Bool
    let errorMessage: String?
    let onSubmit: () -> Void
    let onCancel: () -> Void
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    Text("学校登录需要图形验证码")
                        .font(.headline)
                    Text("请识别下方验证码并输入，用于完成本次网页端授权登录。")
                        .font(.caption)
                        .foregroundStyle(.secondary)
                        .multilineTextAlignment(.center)
                    if let image = UIImage(data: challenge.imageData) {
                        Image(uiImage: image)
                            .resizable()
                            .interpolation(.high)
                            .scaledToFit()
                            .frame(maxWidth: 240, maxHeight: 90)
                            .clipShape(RoundedRectangle(cornerRadius: 10))
                            .padding(10)
                            .glassCard()
                    } else {
                        ContentUnavailableView("验证码图片无法显示", systemImage: "photo.badge.exclamationmark")
                    }
                    TextField("请输入图形验证码", text: $answer)
                        .textFieldStyle(.roundedBorder)
                        .autocorrectionDisabled()
                        .textInputAutocapitalization(.never)
                        .padding(.horizontal, 8)
                    if let errorMessage, !errorMessage.isEmpty {
                        Text(errorMessage)
                            .font(.footnote)
                            .foregroundStyle(.orange)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }
                    Button {
                        onSubmit()
                    } label: {
                        HStack(spacing: 8) {
                            if isProcessing { ProgressView().tint(.white) }
                            Text(isProcessing ? "正在提交…" : "提交验证码")
                                .fontWeight(.semibold)
                        }
                        .frame(maxWidth: .infinity)
                        .frame(height: 48)
                    }
                    .compatGlassProminentButtonStyle()
                    .tint(.indigo)
                    .disabled(isProcessing || answer.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
                .padding()
            }
            .navigationTitle("图形验证码")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("取消") {
                        dismiss()
                        onCancel()
                    }
                }
            }
        }
        .presentationDetents([.medium, .large])
    }
}
