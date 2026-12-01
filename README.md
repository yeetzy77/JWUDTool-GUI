# JWUDTool GUI

![JWUDTool GUI](docs/screenshot.png)

A dark, drag-and-drop desktop app for working with Wii U disc images, built on
[Maschell's JWUDTool](https://github.com/Maschell/JWUDTool). Everything JWUDTool can do,
without typing commands, in one jar that runs on Windows, Linux and macOS.

This repository is a fork of JWUDTool: the original command-line tool is still here and
still works exactly as before, with the GUI added on top.

## Features

* Compress `.wud` and split wudump dumps (`game_part1.wud`) into `.wux`
* Decompress a `.wux` back to `.wud`
* Extract `.app` / `.h3` / `.tmd` / `.cert` / `.tik` files (all, content, ticket or hashes)
* Decrypt a whole disc, or only files matching a pattern (e.g. `/code/app.xml`)
* Verify / compare two images (e.g. a `.wud` against its `.wux`)
* Batch queue: add several images and they run one after another
* Saves Extract / Decrypt results in a folder named after the game, with each title folder
  labelled `(Game)`, `(Update)`, `(DLC)` or `(System title - not needed)`
* Title keys picked up from `game.key` automatically; keys are masked in the log
* Command-line mode: the same jar still works as plain JWUDTool

## Download and run

1. Install **Java 8 or newer** (Windows: [Adoptium Temurin](https://adoptium.net/);
   Linux: `sudo apt install default-jre`, `sudo pacman -S jre-openjdk`, ...).
2. Download `JWUDTool-GUI.zip` from the [Releases](../../releases) page and unzip it.
3. Start it:
   - **Windows:** double-click `JWUDTool-GUI.bat` (or `JWUDTool-GUI.jar`).
   - **Linux:** run `./jwudtool-gui.sh`. Optionally run `./install-linux.sh` once to add it to
     your app launcher and to right-click → **Open With** for `.wud` / `.wux` files
     (user-only, no sudo; undo with `./install-linux.sh --uninstall`).

JWUDTool is built in, so there is nothing else to download. Your `common.key` can go next to
`JWUDTool-GUI.jar`, in `~/.wiiu/common.key`, or be pasted into the app.

## Using it

1. **Add images**: `.wud`, `.wux` or `game_part1.wud` files, or whole folders (searched three
   levels deep, so a `WUDUMP` folder with one folder per game works):
   - drag and drop onto the window,
   - copy them in your file manager and press **Ctrl+V** in the app (or the Paste button),
   - right-click → Open With (after `install-linux.sh`), or `./jwudtool-gui.sh game.wud`,
   - or **+ Add** / click the drop area to browse.
2. **Pick an action tile**: Compress, Decompress, Extract, Decrypt all, Decrypt files or Verify.
3. **Choose where output goes**: next to each image (default) or a folder of your choice.
4. Press **Run**. JWUDTool's own output streams into the log, and each image shows
   Done / Error / Skipped.

### Keys
- **Title key** (Extract / Decrypt only): read from a `game.key` next to the image. Otherwise
  double-click the Title key cell and type the 32 hex characters, or select the row and drop
  or load the `.key` file.
- **Common key** (Extract / Decrypt only): paste it, load `common.key`, or press
  "Save to ~/.wiiu" so both the GUI and the command line find it.
- **Kiosk / dev discs**: turn on "Kiosk / dev disc" and use the dev common key.

### Game-named folders and labels
With "Put results in a folder named after the game" on (the default), Extract and Decrypt first
read the game's name from the disc's `meta.xml`, then save everything in a folder named after it:

```
extracted/The Legend of Zelda Twilight Princess HD/
├── 000500001019E600 (Game)
└── 0005001010060000 (System title - not needed)
```

| Folder starts with | Label | Do you need it? |
| --- | --- | --- |
| `00050000` | Game | Yes |
| `0005000E` | Update | Yes, install after the game |
| `0005000C` | DLC | Yes, if you want the DLC |
| `00050010` / `0005001B` / `00050030` | System title - not needed | No |
| `SI` / `UP` (decrypt only) | Disc info / System update - not needed | No |

### Good to know
- Compress always writes `game.wux` and decompress always writes `game.wud` in the output
  folder, so keep each game in its own folder when batch-compressing (the app warns you).
- Decrypt skips files that already exist unless "Overwrite existing files" is on.
- The divider above the run bar can be dragged to give the log more or less room.

### Hyprland and other wlroots compositors
Java desktop apps run through XWayland, and Hyprland currently doesn't pass drags from native
Wayland apps into XWayland windows, so drag-and-drop from your file manager won't arrive.
Use **Ctrl+V** or **Open With** instead, or start your file manager under XWayland
(e.g. `GDK_BACKEND=x11 thunar`, `QT_QPA_PLATFORM=xcb dolphin`) if you prefer dragging.
`jwudtool-gui.sh` sets `_JAVA_AWT_WM_NONREPARENTING=1`, which tiling compositors need for
Java windows to draw correctly.

## Command-line usage

Run the jar with options instead of file names and it behaves exactly like JWUDTool:

```
java -jar JWUDTool-GUI.jar -in "game.wud" -compress
```

Optional:
- Copy the common.key into the folder next to the .jar or provide the key via the command line
- Copy the game.key into the folder next to the wud image or provide the key via the command line

```
usage:
 -commonkey <WiiU common key>           Optional. HexString. Will be used if no "common.key" in the
                                        folder of this .jar is found
 -dev                                   Required when using discs without a titlekey.
 -compress                              Compresses the input to a .wux file.
 -decompress                            Decompresses the input to a .wud file.
 -decrypt                               Decrypts full the game partition of the given wud.
 -decryptFile <regular expression>      Decrypts files of the game partition that match the regular
                                        expression of the given wud.
 -extract <all|content|ticket|hashes>   Extracts files from the game partition of the given wud
                                        (Arguments optional)
 -help                                  shows this text
 -in <input file>                       Input file. Can be a .wux, .wud or a game_part1.wud
 -noVerify                              Disables verification after (de)compressing
 -out <output path>                     The path where the result will be saved
 -overwrite                             Optional. Overwrites existing files
 -titleKey <WUD title key>              Optional. HexString. Will be used if no "game.key" in the
                                        folder of the wud image is found
 -verify <wudimage1|wudimage2>          Compares two WUD images to find differences
```

### Examples
```
java -jar JWUDTool-GUI.jar -in "game.wud" -out "extracted" -extract all     # .app etc. from a WUD
java -jar JWUDTool-GUI.jar -in "game_part1.wud" -compress                   # split wudump dump -> .wux
java -jar JWUDTool-GUI.jar -in "game.wux" -decrypt                          # decrypt everything
java -jar JWUDTool-GUI.jar -in "game.wud" -decryptFile /code/app.xml        # one file
java -jar JWUDTool-GUI.jar -in "game.wud" -decryptFile /content/Sound/.*    # a folder
```

## Building

Needs a JDK (8 or newer; CI uses 21) and Maven:

```
mvn clean package
```

The runnable jar is written to `target/JWUDTool-GUI-<version>.jar`. Every push is built by
GitHub Actions. To publish a release, create one on GitHub (Releases → Draft a new release,
new tag such as `v1.4`) and the workflow attaches the zip and jar to it automatically.

## Credits

- **Maschell** - JWUDTool and [JNUSLib](https://github.com/Maschell/JNUSLib), which do all the
  actual disc work
- Crediar for [CDecrypt](https://github.com/crediar/cdecrypt)
- All people who have contributed to [vgmtoolbox](https://sourceforge.net/projects/vgmtoolbox/)
- Exzap for the [.wux file format](https://gbatemp.net/threads/wii-u-image-wud-compression-tool.397901/)
- FIX94 for [wudump](https://gbatemp.net/threads/wudump-dump-raw-images-from-a-wiiu-game-disc.451736/)
- yeetzy77 - JWUDTool GUI

## License

JWUDTool GUI is free software, released under the GNU General Public License v3 (see
[LICENSE](LICENSE)), the same licence as JNUSLib, which it includes. The original JWUDTool
code remains the work of Maschell.

## Disclaimer

This project was developed with the use of [Claude Code](https://claude.com/claude-code),
Anthropic's AI coding assistant.
