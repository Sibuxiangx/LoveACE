import SwiftUI
import UIKit

/// 根导航选中项。底部 Tab 与侧栏共用，横竖屏切换时保持同一页面。
enum AppDestination: Hashable {
    case home
    case aac
    case more
    case settings
    case feature(String)
}

/// 横屏（iPad）用侧栏，竖屏（iPad 与 iPhone）用底部 Tab 栏
struct AdaptiveRootView: View {
    @Environment(\.horizontalSizeClass) private var horizontalSizeClass
    @State private var selection: AppDestination = .home
    @State private var isLandscape = false

    /// 仅 iPad 常规宽屏且横屏时使用侧栏；iPhone 与竖屏/窄分屏始终保持底部 Tab 栏。
    private var useSidebarLayout: Bool {
        UIDevice.current.userInterfaceIdiom == .pad
            && horizontalSizeClass == .regular
            && isLandscape
    }

    var body: some View {
        ZStack {
            // 在忽略键盘安全区的独立背景层测量窗口宽高比：
            // 避免弹键盘压缩高度时误判为横屏而销毁 TabView / 导航栈 / 弹窗，同时保留子页面正常的避让键盘行为。
            if UIDevice.current.userInterfaceIdiom == .pad {
                Color.clear
                    .ignoresSafeArea()
                    .allowsHitTesting(false)
                    .accessibilityHidden(true)
                    .onGeometryChange(for: Bool.self) { proxy in
                        proxy.size.width > proxy.size.height
                    } action: { newValue in
                        isLandscape = newValue
                    }
            }

            if useSidebarLayout {
                sidebarLayout
                    .environment(\.wideLayout, true)
            } else {
                tabLayout
            }
        }
        .onAppear { track(selection) }
        .onChange(of: selection) { _, newValue in track(newValue) }
    }

    // MARK: - 竖屏：底部 Tab 栏

    private var tabLayout: some View {
        TabView(selection: tabSelection) {
            HomeView()
                .tabItem { Label("首页", systemImage: "house.fill") }
                .tag(AppDestination.home)
            AACView()
                .tabItem { Label("爱安财", systemImage: "star.fill") }
                .tag(AppDestination.aac)
            MoreView()
                .tabItem { Label("更多", systemImage: "square.grid.2x2.fill") }
                .tag(AppDestination.more)
            SettingsView()
                .tabItem { Label("我的", systemImage: "person.fill") }
                .tag(AppDestination.settings)
        }
    }

    /// 横屏侧栏里选中的功能页，切回竖屏时归到"更多"Tab
    private var tabSelection: Binding<AppDestination> {
        Binding(
            get: {
                if case .feature = selection { return .more }
                return selection
            },
            set: { selection = $0 }
        )
    }

    // MARK: - 横屏：侧栏

    private var sidebarLayout: some View {
        HStack(spacing: 0) {
            NavigationStack {
                List(selection: sidebarSelection) {
                    Section {
                        sidebarRow("首页", systemImage: "house.fill", destination: .home)
                        sidebarRow("爱安财", systemImage: "star.fill", destination: .aac)
                    }
                    ForEach(AppCatalog.sections) { section in
                        Section(section.title) {
                            ForEach(section.items) { item in
                                sidebarRow(item.title, systemImage: item.icon, destination: .feature(item.tag))
                            }
                        }
                    }
                    Section {
                        sidebarRow("我的", systemImage: "person.fill", destination: .settings)
                    }
                }
                .listStyle(.sidebar)
                .navigationTitle("彩带小工具")
                .navigationBarTitleDisplayMode(.inline)
            }
            .frame(width: 180)
            Divider()
            detail(for: selection)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
    }

    /// 侧栏行。选中底色固定为青色，不依赖系统焦点状态（失焦时系统会变灰）。
    private func sidebarRow(_ title: String, systemImage: String, destination: AppDestination) -> some View {
        Label(title, systemImage: systemImage)
            .tag(destination)
            .listRowBackground(sidebarRowBackground(destination))
    }

    @ViewBuilder
    private func sidebarRowBackground(_ destination: AppDestination) -> some View {
        if selection == destination {
            RoundedRectangle(cornerRadius: 10)
                .fill(Color.teal.opacity(0.3))
                .padding(.horizontal, 8)
        } else {
            Color.clear
        }
    }

    private var sidebarSelection: Binding<AppDestination?> {
        Binding(
            get: { selection },
            set: { if let value = $0 { selection = value } }
        )
    }

    @ViewBuilder
    private func detail(for destination: AppDestination) -> some View {
        switch destination {
        case .home: HomeView()
        case .aac: AACView()
        case .more: MoreView()
        case .settings: SettingsView()
        case .feature(let tag):
            AppCatalog.destinationView(for: tag)
        }
    }

    // MARK: - 统计

    /// 首页、爱安财、更多、我的沿用原来的统计名称；侧栏里的功能页不新增统计
    private func track(_ destination: AppDestination) {
        switch destination {
        case .home: Analytics.shared.trackScreen("首页")
        case .aac: Analytics.shared.trackScreen("爱安财")
        case .more: Analytics.shared.trackScreen("更多")
        case .settings: Analytics.shared.trackScreen("我的")
        case .feature: break
        }
    }
}
