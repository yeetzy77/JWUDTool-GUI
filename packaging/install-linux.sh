#!/bin/sh
# Adds JWUDTool GUI to your app launcher and to "Open with" for .wud/.wux files.
# Installs for your user only (no sudo). Run again after moving this folder.
# Undo with: ./install-linux.sh --uninstall
set -e
DIR="$(cd "$(dirname "$(readlink -f "$0")")" && pwd)"
APPS="${XDG_DATA_HOME:-$HOME/.local/share}/applications"
MIME="${XDG_DATA_HOME:-$HOME/.local/share}/mime"
ICONS="${XDG_DATA_HOME:-$HOME/.local/share}/icons/hicolor/64x64/apps"

if [ "$1" = "--uninstall" ]; then
    rm -f "$APPS/jwudtool-gui.desktop" "$MIME/packages/jwudtool-gui.xml" "$ICONS/jwudtool-gui.png"
    command -v update-mime-database >/dev/null && update-mime-database "$MIME" || true
    command -v update-desktop-database >/dev/null && update-desktop-database "$APPS" || true
    echo "Removed JWUDTool GUI from the launcher and Open-with menus."
    exit 0
fi

mkdir -p "$APPS" "$MIME/packages" "$ICONS"
cp "$DIR/icon.png" "$ICONS/jwudtool-gui.png"

cat > "$MIME/packages/jwudtool-gui.xml" <<XML
<?xml version="1.0" encoding="UTF-8"?>
<mime-info xmlns="http://www.freedesktop.org/standards/shared-mime-info">
  <mime-type type="application/x-wiiu-wud">
    <comment>Wii U disc image</comment>
    <glob pattern="*.wud"/>
  </mime-type>
  <mime-type type="application/x-wiiu-wux">
    <comment>Compressed Wii U disc image</comment>
    <glob pattern="*.wux"/>
    <magic priority="60"><match type="string" offset="0" value="WUX0"/></magic>
  </mime-type>
</mime-info>
XML

cat > "$APPS/jwudtool-gui.desktop" <<DESKTOP
[Desktop Entry]
Type=Application
Name=JWUDTool GUI
Comment=Compress, extract, decrypt and verify Wii U disc images
Exec="$DIR/jwudtool-gui.sh" %F
Icon=jwudtool-gui
Terminal=false
Categories=Utility;Game;
MimeType=application/x-wiiu-wud;application/x-wiiu-wux;
StartupWMClass=de-mas-jwudtool-gui-JWUDToolGUI
DESKTOP

command -v update-mime-database >/dev/null && update-mime-database "$MIME" || true
command -v update-desktop-database >/dev/null && update-desktop-database "$APPS" || true
echo "Installed. Right-click a .wud or .wux file -> Open With -> JWUDTool GUI."
echo "If the app is already open, the files are added to the open window."
