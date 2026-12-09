Name:           loveace-go
Version:        %{appversion}
Release:        1%{?dist}
Summary:        Campus study and life toolbox
License:        Apache-2.0
URL:            https://github.com/Sibuxiangx/LoveACE
BuildArch:      x86_64
# MyGo already strips its executable. Preserve identical bytes across formats.
%global __os_install_post %{nil}
Requires:       libgtk-3.so.0()(64bit)
Requires:       (libwebkit2gtk-4.1.so.0()(64bit) or libwebkit2gtk-4.0.so.37()(64bit))
Requires:       libsecret-1.so.0()(64bit)

%description
LoveACE native Go desktop application and smart scheduling interface.

%install
install -Dm755 %{appbinary} %{buildroot}/opt/loveace-go/%{appslug}
install -Dm644 %{desktopfile} %{buildroot}/usr/share/applications/loveace-go.desktop
install -Dm644 %{appicon} %{buildroot}/usr/share/icons/hicolor/512x512/apps/loveace-go.png
install -d %{buildroot}/usr/bin
ln -s ../../opt/loveace-go/%{appslug} %{buildroot}/usr/bin/loveace-go

%files
/opt/loveace-go
/usr/bin/loveace-go
/usr/share/applications/loveace-go.desktop
/usr/share/icons/hicolor/512x512/apps/loveace-go.png
