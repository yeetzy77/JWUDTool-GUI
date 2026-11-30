#!/bin/sh
# Starts JWUDTool GUI. Needs Java 8 or newer (e.g. sudo apt install default-jre / sudo pacman -S jre-openjdk).
# Any files given (or opened via "Open with") are added to the list; if the app is already open they go to that window.
# Tiling Wayland compositors (Hyprland, Sway, ...) need this for Java windows to draw correctly.
export _JAVA_AWT_WM_NONREPARENTING=1
exec java -jar "$(dirname "$(readlink -f "$0")")/JWUDTool-GUI.jar" "$@"
