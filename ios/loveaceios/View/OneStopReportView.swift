import SwiftUI
import UniformTypeIdentifiers

struct OneStopReportView: View {
    @Environment(AuthViewModel.self) private var authVM
        @State private var formStatus = "正在连接学校门户…"
        @State private var loadedForm: PortalService.OneStopForm?
        @State private var title = ""
        @State private var contact = ""
        @State private var isChoosingFile = false
        @State private var attachmentURL: URL?
        @State private var fileSelectionFailed = false
        @State private var description = ""

        var body: some View {
            Form {
                Text(formStatus)
                Section("联系方式") {
                    TextField("请输入你的联系方式", text: $contact)
                }
                Section("问题标题(必填)") {
                    TextField("请简要概括问题", text: $title)
                }
                Section("问题描述") {
                    TextField("请描述你遇到的问题", text: $description,axis: .vertical)
                        .lineLimit(4...10)
                }
                Section("附件") {
                    Button(attachmentURL == nil ? "选择附件" : "更换附件") {
                        fileSelectionFailed = false
                            isChoosingFile = true
                    }

                    if let attachmentURL {
                        Label(attachmentURL.lastPathComponent, systemImage:"paperclip")
                    }

                    if fileSelectionFailed {
                        Text("文件选择失败，请重新选择")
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
                .fileImporter(isPresented: $isChoosingFile, allowedContentTypes: [.data]) { result in
                    switch result {
                        case .success(let url):
                            attachmentURL = url
                        case .failure:
                                fileSelectionFailed = true
                    }
                }
        }
}

#Preview {
    NavigationStack {
        OneStopReportView()
    }
    .environment(AuthViewModel())
}
