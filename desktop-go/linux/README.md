# Linux 桌面端（x86_64）

Go/MyGo 原生主界面通过系统 GTK 3 运行；智能排课的 Flutter Web 资源嵌入可执行文件，由系统 WebKitGTK 显示。与旧 Flutter 桌面端及其 AppImage 是不同应用。当前打包目标为 Debian 13、Ubuntu 24.04、Fedora 45 和 Rocky Linux 9（RHEL 9 同系）；其他版本需自行测试。发行文件未经签名，不包含自动更新功能。

## 构建

需要 x86_64 Linux、`desktop-go/go.mod` 指定的 Go 版本、Flutter 3.50.1、Python 3、curl、tar、sha256sum、rpmbuild 和 desktop-file-validate。Debian/Ubuntu 可安装 `rpm desktop-file-utils curl`；Fedora 可安装 `rpm-build desktop-file-utils curl`。需要网络下载 Go/Flutter 依赖和固定版本的 AppImage 工具，工具下载后校验 SHA-256。

在仓库根目录执行：

```bash
./desktop-go/linux/build.sh
cd desktop-go/build/linux-packages
sha256sum -c SHA256SUMS
```

产物为 `loveace-go_<版本>_amd64.deb`、`loveace-go-<版本>-1.x86_64.rpm`、`LoveACE-Go-<版本>-x86_64.AppImage` 和 `SHA256SUMS`。三者来自同一次构建；脚本重新生成嵌入的智能排课网页，构建后恢复工作区中原本的 `smartui/dist` 和锁文件。不要同时运行多个构建或修改这些文件。不注入遥测密钥，因此不会发送遥测数据。

## CI 与发布

相关 PR 自动执行 Go 检查、发布清单测试及三种格式打包，只上传 Actions 工件，不使用发布密钥。维护者可在 `main` 上手动运行 Linux 工作流：默认 `dry_run=true`，仅构建；确认需要发布时，将 `dry_run` 设为 `false`。发布任务使用 `S3` 环境，与其他 manifest 发布任务串行执行，并在上传前再次检查 SHA-256。

三个安装包作为同一个 Linux 版本发布到现有 S3/CDN，下载页从 manifest v2 列出三者及 SHA-256。旧清单只有一个链接，继续指向 AppImage。发布不会创建 GitHub Release，也不会为 Go Linux 客户端启用自动更新或强制更新。

上线顺序（均须维护者明确确认）：

1. 合并相关代码后，在 `main` 手动运行 `deploy-release-metadata.yml`，选择 `deploy-page` 部署下载页面。
2. 在 `main` 手动运行 `build-desktop-go-linux.yml`，先保留默认 `dry_run=true` 检查构建产物；确认后另一次运行设置 `dry_run=false` 发布软件包与清单。
3. 检查 `https://release.loveace.top/loveace/manifest_v2.json` 的 Linux 条目包含三个格式及各自 SHA-256；从 `https://release.loveace.top/loveace/download.html` 下载并验证软件包。页面缓存或备用域名可能延迟更新，应分别核查。

Linux 软件包采用内容摘要目录，重试上传不会覆盖旧清单指向的文件。发布清单 v2 和旧清单是两次写入，不具备跨文件事务：若发布中途失败，先检查两份清单。若 v2 已正确发布而旧清单写入失败，使用现有 `bootstrap` 操作从确认无误的 v2 重新生成旧清单，不要重传软件包。Linux 的 build 必须高于清单中现有 Linux build；要回退功能，应将修复或还原后的代码以更高版本和 build 发布。

## 安装与卸载

```bash
# Debian / Ubuntu；软件包名称由上游 MyGo 按应用名称转写。
sudo apt install ./loveace-go_<版本>_amd64.deb
loveace-go
sudo apt remove cai-dai-xiao-gong-ju

# Fedora / Rocky 9
sudo dnf install ./loveace-go-<版本>-1.x86_64.rpm
loveace-go
sudo dnf remove loveace-go

# AppImage，不需要安装；将文件名替换为实际版本
chmod +x LoveACE-Go-<版本>-x86_64.AppImage
./LoveACE-Go-<版本>-x86_64.AppImage
```

也可以从应用菜单启动。卸载软件包不会删除用户数据。Linux 版不会自动更新：请从可信来源下载并验证新版 DEB/RPM 后安装，或者退出程序后手动替换 AppImage。

## 运行依赖和排错

- DEB/RPM 由包管理器安装 GTK 3、WebKitGTK 和 libsecret；RPM 支持 WebKitGTK 4.1 或 4.0（Rocky 9）。AppImage **不捆绑**这些库，须先从发行版仓库安装：Debian/Ubuntu 为 `libgtk-3-0`、`libwebkit2gtk-4.1-0`、`libsecret-1-0`；Fedora 为 `gtk3`、`webkit2gtk4.1`、`libsecret`；Rocky 9 为 `gtk3`、`webkit2gtk3`、`libsecret`。某些 Ubuntu 版本 GTK 包名带 `t64`，以系统仓库为准。
- 无 WebKitGTK 时主窗口仍可运行，但打开智能排课会提示安装依赖。需要正常的图形会话，以及支持 OpenGL 的图形驱动。
- “记住密码”需要桌面会话中的 Secret Service（例如 GNOME Keyring 或 KeePassXC）及会话 D-Bus。不可用时可手动登录，但不会将密码写入文件。
- AppImage 直接运行通常需要 FUSE。不可用时，在**空目录**中运行 `path/to/LoveACE-Go-<版本>-x86_64.AppImage --appimage-extract`，然后执行 `./squashfs-root/AppRun`；也可尝试设置 `APPIMAGE_EXTRACT_AND_RUN=1`。
- 发布前应在目标发行版真实图形桌面上验证登录、智能排课和桌面集成；容器包管理器检查不等同于 GUI 验证。不要在日志或问题报告中附带学号、密码、Cookie 或 Token。
