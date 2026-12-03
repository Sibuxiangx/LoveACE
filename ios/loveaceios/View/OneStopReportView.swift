import SwiftUI

struct OneStopReportView: View {
    @Environment(AuthViewModel.self) private var authVM
        @State private var formStatus = "正在连接学校门户…"
        @State private var loadedForm: PortalService.OneStopForm?
        @State private var title = ""
        @State private var contact = ""
        @State private var description = ""

        @State private var isSubmitting = false
        @State private var requiresCheckingSchoolRecord = false
        @State private var submissionMessage: String?
        @State private var requestID: String?

        private var canSubmit: Bool {
            loadedForm != nil && !isSubmitting && !requiresCheckingSchoolRecord && requestID == nil &&
                [contact, title, description].allSatisfy {
                    !$0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                }
        }

        var body: some View {
            Form {
                Text(formStatus)
                Section("联系方式（必填）") {
                    TextField("请输入你的联系方式", text: $contact)
                }
                Section("问题标题(必填)") {
                    TextField("请简要概括问题", text: $title)
                }
                Section("问题描述（必填）") {
                    TextField("请描述你遇到的问题", text: $description,axis: .vertical)
                        .lineLimit(4...10)
                }
                Section {
                    if let requestID {
                        Label("提交成功，流程编号：\(requestID)", systemImage: "checkmark.circle")
                    } else {
                        Button {
                            guard canSubmit, let loadedForm, let portal = authVM.portalService else { return }
                            isSubmitting = true
                            submissionMessage = nil
                            Task {
                                await submit(using: portal, form: loadedForm)
                            }
                        } label: {
                            if isSubmitting {
                                ProgressView("正在提交…")
                            } else {
                                Text("提交")
                            }
                        }
                        .disabled(!canSubmit)
                    }
                    if let submissionMessage {
                        Text(submissionMessage)
                            .foregroundStyle(.secondary)
                    }
                }
            }
            .navigationTitle("问题上报")
                        .task {
                loadedForm = nil
                formStatus = "正在连接学校门户…"

                guard let portal = authVM.portalService else {
                    formStatus = "请先登录校园账号"
                    return
                }

                do {
                    let form = try await portal.loadOneStopForm()
                    loadedForm = form
                    formStatus = "已连接：\(form.name)"
                } catch {
                    formStatus = PortalErrorMessage.text(for: error)
                }
            }
        }

    private func submit(using portal: PortalService, form: PortalService.OneStopForm) async {
        defer { isSubmitting = false }
        do {
            switch try await portal.submitOneStopReport(
                form: form, contact: contact, title: title, description: description
            ) {
            case .submitted(let id):
                requestID = id
            case .rejected(let message):
                submissionMessage = message
            case .unconfirmed:
                requiresCheckingSchoolRecord = true
                submissionMessage = "无法确认提交结果。请先到学校的一站式平台查看是否已有这条记录。"
            }
        } catch {
            submissionMessage = PortalErrorMessage.text(for: error)
        }
    }
}

#Preview {
    NavigationStack {
        OneStopReportView()
    }
    .environment(AuthViewModel())
}
