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

## Linux: launcher and "Open with" (recommended)
Run `./install-linux.sh` once. It adds JWUDTool GUI to your app launcher and to
right-click → **Open With** for `.wud` / `.wux` files (user-only, no sudo).
If the GUI is already open, opened files are added to that window.
Undo with `./install-linux.sh --uninstall`.

## Adding images
- **Drag and drop** onto the window (Windows, macOS, X11, GNOME/KDE Wayland).
- **Copy and paste**: copy files in your file manager (Ctrl+C), click the GUI, press **Ctrl+V**
  (or the Paste button). Copied paths as text work too.
- **Open With** from your file manager (see above), or `./jwudtool-gui.sh file.wud`.
- **+ Add** / click the drop area to browse.

### Hyprland (and some other wlroots compositors)
Java desktop apps run through XWayland, and Hyprland currently doesn't pass drags from
native Wayland apps into XWayland windows, so drag-and-drop from your file manager won't
arrive. Use **Ctrl+V** or **Open With** instead, or start your file manager under XWayland
(e.g. `GDK_BACKEND=x11 thunar`, `QT_QPA_PLATFORM=xcb dolphin`) if you prefer dragging.
`jwudtool-gui.sh` already sets `_JAVA_AWT_WM_NONREPARENTING=1`, which tiling compositors need
for Java windows to draw correctly.

## Using it

1. Add `.wud`, `.wux` or `game_part1.wud` files (or whole game folders) — see "Adding images".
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

### Game-named folders and labels
With "Put results in a folder named after the game" on (the default), Extract and Decrypt
first read the game's name from the disc's `meta.xml`, then save everything in a folder named
after it. Each title folder JWUDTool creates is labelled:

| Folder starts with | Label | Do you need it? |
| --- | --- | --- |
| `00050000` | Game | Yes |
| `0005000E` | Update | Yes, install after the game |
| `0005000C` | DLC | Yes, if you want the DLC |
| `00050010` / `0005001B` / `00050030` | System title - not needed | No |
| `SI` / `UP` (decrypt only) | Disc info / System update - not needed | No |

Example: `extracted/The Legend of Zelda Twilight Princess HD/000500001019E600 (Game)`.

### Good to know (JWUDTool behaviour)
- Compress always writes `game.wux`, decompress always writes `game.wud`, in the output folder.
  Keep each game in its own folder when batch-compressing (the GUI warns you otherwise).
- Extract writes one subfolder per title ID; decrypt writes one subfolder per partition.
- Decrypt skips files that already exist unless "Overwrite" is ticked.

## Building from source
Run `./build.sh` (Linux/macOS) or `build.bat` (Windows). Needs a JDK 8+.

## Credits
JWUDTool and JNUSLib by Maschell. This GUI only runs the official JWUDTool jar.
