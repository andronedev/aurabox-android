<div align="center">

# Aurabox for Android

**The Divoom Aurabox in your hand, with the light of its 10 by 10 screen.**

[![Version 0.1, beta](https://img.shields.io/badge/version-0.1.0-orange)](#state)
[![MIT licence](https://img.shields.io/badge/licence-MIT-blue)](LICENSE)

![A finger goes through the views of the box: rainbow, pulse, fire, rain, then a drawing](docs/images/hero.gif)

*The application itself, with its demo box.*

</div>

The remote of the open [Aurabox firmware](https://github.com/andronedev/aurabox-firmware): what the box shows, the application shows, and takes its colour.

| | |
|---|---|
| **Views** | swipe through the eleven of them, as on the box |
| **Music** | play, pause, skip, volume |
| **Drawing** | paint on the LEDs, live on the box, and keep what you like |
| **Settings** | lamp, brightness, bass, alarm, sleep timer, °C or °F |
| **Updates** | says when the firmware or the application has a new version |
| **Private** | no account, no tracking, no microphone, no position. The Internet serves only to look for updates, and that can be switched off |

![Fire, a drawing, the settings, and the clock in the light theme](docs/images/screens.png)

## State

> [!NOTE]
> **Beta.** Used on one phone, a Pixel 8a, with one real box. All the rest is tested against a box in software that answers as the firmware does, from the [protocol](https://github.com/andronedev/aurabox-firmware/blob/main/docs/protocol.md). Expect surprises.

## What you need

- A Divoom Aurabox with [our firmware](https://github.com/andronedev/aurabox-firmware), 1.1.0 or later for everything. The original one does not answer this application.
- Android 8 or later.

No box? "Try the demo" has one inside. In English and French.

## Build

JDK 17 or later and the Android SDK.

```bash
./gradlew verify
```

It checks everything and leaves `app/build/outputs/apk/debug/app-debug.apk`.

[Architecture](docs/architecture.md) · [Design](docs/design.md) · [Signing a release](docs/release.md)

## Notes

- Made by [androne.dev](https://androne.dev).
- An independent project, not affiliated with Divoom. Aurabox is the name of their product.
- [MIT licence](LICENSE). The typeface is Google Sans Flex, cut down to what is used here, under the [SIL Open Font License](licenses/google-sans-flex.txt).
