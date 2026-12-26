# Design

Material 3 Expressive, with one idea of ours: **the application takes the light of the box**. The screen of 10 × 10 LEDs is the star; everything else is grey, but for one colour, that of what the box shows.

## Rules

- One large gesture for each screen. On the home, the finger moves the views under the LEDs, column by column.
- Two families of shapes: the rounded square of a LED, and the pill of what waits to be touched. A shape says a state: play is a pill, and a rounded square once the music plays.
- One accent at a time. White stands for no colour: standby, Bluetooth off.
- 45 words at most at first sight. One name in the wide typeface, `displayLarge`.
- The box always stays in place from one state to the other.
- What goes wrong keeps the same screen: the Bluetooth sign, a name, one sentence at most, one button and a quiet way out.
- The application says only what the box says. An unknown value shows two dashes, as on the box.

## Pieces

| Piece | Where | What |
|---|---|---|
| `AuraboxTheme(accent)` | `theme/` | Colours made from a `LedColor`, light and dark; typeface; shapes; expressive motion. `ColorsTest` measures the contrasts |
| `LedScreen(picture)` | `led/` | The front of the box and its light, at any size. Takes a function, so that a new picture draws without composing. `isShining = false` for a small one in a list |
| `HomeScreen(state, now, actions)` | `home/` | All the states of `HomeState`. Knows neither the link nor the clock |
| `ViewSwipe` | `home/` | The views side by side, moved by whole dots |
| `SettingsScreen(state, updates, …)` | `settings/` | The views as small screens, then one card for each setting. `Choices`: a pill waits, a rounded square is chosen; the colours of the lamp do the same. `Brightness`: one LED for each step |
| `DrawingScreen(state, actions)` | `drawing/` | The finger paints on the LEDs. Eight colours, black included; one button keeps the drawing or no longer, beside those kept |
| `NewsCard` | `settings/` | An update: one line that opens. On the home, only a lit LED on the button of the settings |

The icon is an A on 5 × 5 LEDs, lit from the corner by three of their colours.

In the settings, only the view the box shows moves. What the box does not say has nothing chosen.

`LedColor.light` is the colour of a LED, the same as in the pictures of the firmware. `HomeState.accent` gives each view its colour.

## Pictures

`./gradlew :app:testDebugUnitTest` leaves the home, the settings and the drawing in all their states in `app/build/outputs/captures`, without a device. Look at them after any change: small and large phone, large text, light and dark.
