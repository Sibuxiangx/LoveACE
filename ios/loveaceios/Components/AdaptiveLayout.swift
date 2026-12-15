import SwiftUI

/// iPad 横屏（侧栏布局）时为 true，由 AdaptiveRootView 注入。
/// 子页面据此选择双栏或分栏；竖屏和 iPhone 保持单列。
private struct WideLayoutKey: EnvironmentKey {
    static let defaultValue = false
}

/// 当前视图是否已位于外层 NavigationStack 内（例如从「更多」Tab 推入时）。
/// 子页面据此避免再嵌套一层 NavigationStack。
private struct InNavigationStackKey: EnvironmentKey {
    static let defaultValue = false
}

extension EnvironmentValues {
    var wideLayout: Bool {
        get { self[WideLayoutKey.self] }
        set { self[WideLayoutKey.self] = newValue }
    }

    var inNavigationStack: Bool {
        get { self[InNavigationStackKey.self] }
        set { self[InNavigationStackKey.self] = newValue }
    }
}

private struct InNavigationStackKey: EnvironmentKey {
    static let defaultValue = false
}

extension EnvironmentValues {
    /// 当前页面是否已位于父级 NavigationStack 中（如「更多」页的 NavigationLink 目标）。
    /// 为 true 时页面不应再自建第二层 NavigationStack。
    var inNavigationStack: Bool {
        get { self[InNavigationStackKey.self] }
        set { self[InNavigationStackKey.self] = newValue }
    }
}

extension View {
    /// 限制内容的阅读宽度并居中。内容宽度不足时不起作用（iPhone 竖屏）。
    func readableWidth(_ maxWidth: CGFloat) -> some View {
        frame(maxWidth: maxWidth).frame(maxWidth: .infinity)
    }
}

extension View {
    /// 宽屏列表的选中底：圆角、左右内缩，不贴边
    func wideRowSelection(_ isSelected: Bool, tint: Color = .teal) -> some View {
        listRowBackground(
            RoundedRectangle(cornerRadius: 10)
                .fill(isSelected ? tint.opacity(0.25) : Color.clear)
                .padding(.horizontal, 8)
        )
    }
}
