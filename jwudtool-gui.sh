#!/bin/sh
# Starts JWUDTool GUI. Needs Java 8 or newer (e.g. sudo apt install default-jre).
exec java -jar "$(dirname "$(readlink -f "$0")")/JWUDTool-GUI.jar" "$@"
