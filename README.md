# JWUDTool GUI

![JWUDTool GUI](docs/screenshot.png)

A drag-and-drop window for Maschell's JWUDTool (https://github.com/Maschell/JWUDTool).
It runs the official JWUDTool jar for you, so every feature of the command-line tool
is available without typing commands. Works on Windows and Linux (and macOS).

## Setup (once)

1. Install Java 8 or newer (Windows: Adoptium Temurin JRE; Linux: `sudo apt install default-jre`).
2. Download **JWUDTool-0.4.jar** from https://github.com/Maschell/JWUDTool/releases
   and put it in this folder, next to `JWUDTool-GUI.jar`. The GUI finds it automatically.
3. Optional: put your `common.key` in this folder too (or load it in the GUI and press
   "Save to ~/.wiiu"). It is only needed for Extract / Decrypt.

## Starting it

- Windows: double-click `JWUDTool-GUI.bat` (or `JWUDTool-GUI.jar`).
- Linux: run `./jwudtool-gui.sh` (or `java -jar JWUDTool-GUI.jar`).
- You can also pass image paths: `./jwudtool-gui.sh /games/game.wud`.

## Using it

1. Drag `.wud`, `.wux` or `game_part1.wud` files (or whole game folders) into the window.
   You can queue several and they run one after another.
2. Click an action tile: Compress, Decompress, Extract, Decrypt all, Decrypt files or Verify.
3. Pick where the output goes (default: next to each image).
4. Press **Run**. Progress and JWUDTool's own messages appear in the log; each row shows
   Done / Error / Skipped. "Open output folder" jumps to the result.

### Keys
- **Title key** (per game, Extract/Decrypt only): picked up automatically from a `game.key`
  next to the image. Otherwise type the 32 hex characters into the Title key column,
  or drop the `.key` file onto the window with the row selected. Double-click the Title key cell to type one.
- **Common key** (Extract/Decrypt only): paste it, load `common.key`, or drop it on the window.
- Kiosk/dev discs: turn on "Kiosk / dev disc" in the Keys card and use the dev common key.
- Keys are hidden (`1234****`) in the log, so the log is safe to share.

### Good to know (JWUDTool behaviour)
- Compress always writes `game.wux`, decompress always writes `game.wud`, in the output folder.
  Keep each game in its own folder when batch-compressing (the GUI warns you otherwise).
- Extract writes one subfolder per title ID; decrypt writes one subfolder per partition.
- Decrypt skips files that already exist unless "Overwrite" is ticked.

## Building from source
Run `./build.sh` (Linux/macOS) or `build.bat` (Windows). Needs a JDK 8+.

## Credits
JWUDTool and JNUSLib by Maschell. This GUI only runs the official JWUDTool jar.
