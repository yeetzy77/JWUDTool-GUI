#!/bin/sh
# Builds JWUDTool-GUI.jar (needs a JDK 8 or newer).
set -e
cd "$(dirname "$0")"
rm -rf out && mkdir out
javac --release 8 -d out src/*.java
jar cfm JWUDTool-GUI.jar manifest.txt -C out .
echo "Built JWUDTool-GUI.jar"
