# Architecture

Three Gradle modules, each knowing only the one before it.

| Module | What | Depends on |
|---|---|---|
| `protocol` | The bytes: frames, commands, answers, state, pictures. Plain Kotlin, no coroutine, no Android | nothing |
| `link` | Speaking to a box: one command at a time, each with its answer. Also the simulated box. Plain Kotlin | `protocol` |
| `app` | The Android application, in Compose | `link` |

The contract is the [protocol of the firmware](https://github.com/andronedev/aurabox-firmware/blob/main/docs/protocol.md).

## From a tap to the box

```
BoxViewModel ─ send(SetView(FIRE)) → BoxLink ─ frame → Transport ─ bytes → box
             ←────────── Unit ────────        ← Answer ─ FrameReader ← bytes ──
```

- **`Command<T>`** knows its bytes and how to read its answer, a `T`: `link.send(GetState)` gives a `BoxState`. An `Order` is a command whose answer only says "done". Impossible values cannot be built.
- **`BoxLink`** keeps the order, waits 2 seconds at most and throws a `LinkException`: `Refused`, `TimedOut`, `Unreadable` or `Closed`. `post` does not wait: it is for pictures drawn live. A closed link stays closed; connecting again makes a new one.
- **`Transport`** carries bytes. `SimulatedTransport` reaches the simulated box; `SerialTransport`, in `app`, a real one through its Bluetooth serial port.

## The simulated box

`SimulatedBox` answers byte for byte as the firmware does. It serves the tests, the pictures of the documentation and whoever has no box.

- It does not ring, and it always has a phone that plays a made up song.
- Standby hangs up without an answer, as with a real one.
- `screen()` exists only there, for the tests.

## The connection

`BoxViewModel` keeps the box connected while the application is seen, whatever happens, from one place: `live`. It starts again when Bluetooth, the permission or what the user wants changes.

| When | Then |
|---|---|
| the application is no longer seen | it hangs up after 5 seconds: the box has two places only |
| the connection is lost | two tries, then "Not found" and a button. No endless calls: they take the air from the music |
| standby is asked | the box hangs up. The screen stays on "Standby"; "Turn on" connects again, then sends `E0 01` |
| the box refuses `E1` | it is the original firmware: hang up and say so |
| the pairing fails | "No box", which says how to pair |

- **A full box cannot be told from one that is away**: with two devices connected, the firmware stops listening for calls. One screen says both.
- **Finding a box** (`BoxFinder`): one already paired is used at once; otherwise Android searches and shows its own list (Companion Device), which needs neither the position nor the right to scan.
- **Permissions**: `BLUETOOTH_CONNECT` from Android 12, asked at the first "Connect"; before, only two that need no question.
- The address of the last box is kept on the phone. Beside it, only the drawings and what [the updates](#the-updates) need.

## The picture of the box

**A real box never sends its picture.** The application draws it from the state, with the simulated box as with a real one: `draw(view, state.scenery(time, now), now)`, in `link/.../screen`, follows the scenes of the firmware. The music is made up (`Music.demo`): it evokes the view, it is not what the box plays.

**A drawing** is a picture the application sends (`44`), so it knows it. The state ignores pictures: `46` says that there is one, with the number it also gives the rain, which the state tells apart. A picture sent by another device is shown as two dashes. While a finger draws, the box gets 10 pictures a second at most, and always the last one.

## What was asked, and what the box says

`BoxViewModel` shows a view or a volume as soon as it is asked, then reads the state again. It reads it every 2 seconds too while the application is seen, since the box has buttons. A state read while an order is on its way is late: it is ignored.

An alarm, the sleep timer and the unit are not in the state: they are read when connecting, after changing one, and every 2 seconds while the settings are seen. What the box refuses to say is null, and shown as unknown.

## The updates

`UpdatesViewModel` compares what is installed with the releases of this project and of the firmware on GitHub, betas included.

- Once a day at most, on opening the application, or when asked. It can be switched off. It is the only use of the Internet.
- The request holds nothing on the user, not even the model of the phone, which Android would add by itself.
- No answer (offline, a private project) says nothing, but to whoever asked: "No answer for now".
- A box that refuses `E8` counts as 1.0.0. Nothing is said of a box that is not connected, nor of the demo.
- The application installs nothing: it shows what is new and opens the guide, or the page of the releases.

## What the state says

`E1` gives a `BoxState`. Its `settings` (brightness, lamp, sound, 12 hours) came with the firmware 1.1.0 and are null with 1.0.0-beta. Bytes added later are ignored.

## Build

JDK 17 or later and the Android SDK 37.1. One command checks everything, format, tests and lint, and makes `app/build/outputs/apk/debug/app-debug.apk`:

```bash
./gradlew verify
```

The two images of the README come from the application itself:

```bash
README_PICTURES=1 ./gradlew :app:testDebugUnitTest --tests '*ReadmePictures*'
cd app/build/outputs/captures/readme
ffmpeg -y -framerate 15.625 -i hero-%03d.png -vf "split[a][b];[a]palettegen=stats_mode=full[p];[b][p]paletteuse=dither=bayer:bayer_scale=4:diff_mode=rectangle" hero.gif
ffmpeg -y -i screens.png -vf scale=1600:-1:flags=lanczos ../screens.png
```

`./gradlew ktlintFormat` fixes the format. Versions are in `gradle/libs.versions.toml`, stable ones only. To sign an APK: [release](release.md).
