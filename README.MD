# Weathering Heights

A weather app that shows what accessibility work changes. It has an **Accessibility** switch: with
it on, the app is made for screen readers too. With it off, it is the same app as somebody would
write it who has only ever looked at the screen. Both look almost the same.

![The same screen in both versions, blue with accessibility and red without](docs/both-versions.png)

## Try it

1. Install the version with sample data, which needs no key and no network:
   `./gradlew installMockDebug`
2. Switch on TalkBack in the settings of the device (Accessibility > TalkBack).
3. Open the app, choose a city (the samples are Sydney, Melbourne, London, New York and Mumbai),
   and swipe through the screen.
4. Open *More options* at the top right and switch *Accessibility* off. The app turns red. The place,
   the scroll position and an open search stay as they are. Swipe through the same screen again.

The menu and its switch are labelled in both versions, so that there is always a way back. The
setting is saved, and the widgets on the home screen follow it.

## What differs, and where

Everything is in one package, [`ui/accessibility`](app/src/main/java/com/alimuzaffar/weatherapp/ui/accessibility).
In [`Pieces.kt`](app/src/main/java/com/alimuzaffar/weatherapp/ui/accessibility/Pieces.kt) each piece
has its two versions next to each other. The screens use the pieces and do not know which one they
get.

| | Accessibility on | Accessibility off | Code |
|---|---|---|---|
| Opening the app | "Welcome to the Weathering Heights app." | The name of the app | `WindowTitle` |
| Changing the screen | The title of the new screen is announced | Nothing | `screen` |
| Titles | Headings to jump between | Plain text | `title` |
| Icon buttons | Say what they do | Unlabelled | `ActionIcon`, `SearchButton` |
| Current weather | One stop, one sentence, announced when it has loaded | One stop for each text | `currentWeather` |
| After choosing a place | The focus is on its weather | The focus is lost | `currentWeather` |
| A day | "Monday, light rain, with a low of 12 degrees celsius and a high of 21 degrees celsius." | "MON", "12°", "21°", and nothing for the icon | `forecastDay` |
| Problems | The message gets the focus | The message is only on the screen | `problemMessage` |
| Fahrenheit switch | The whole row is the switch | A text, and a switch without a label | `SwitchRow` |
| Search field | Has a label | Has a placeholder, gone after the first letter | `SearchField` |
| Search results | "3 places found" is announced | Only on the screen | `searchStatus` |
| Recent places | One stop each, delete is an action, the current one is "selected" | A second, unlabelled button after each | `RecentPlaceRow` |
| After deleting | The focus goes to the title, which offers to undo | The focus is lost | `recentTitle` |
| Link to OpenWeather | A button | Grey text | `Link` |
| Units and countries | "21 degrees celsius", "Sydney, Australia" | "21°C", "Sydney, AU" | `Spoken.kt` |
| Colors | Text has a contrast of at least 4.5:1 | White on red, light grey for secondary text | `Theme.kt` |
| Widgets | One label with full sentences | Whatever their texts add up to | `widgetLabel` in `Spoken.kt` |

What is spoken is in [`strings_accessibility.xml`](app/src/main/res/values/strings_accessibility.xml),
ready to be translated.

Compose does some of this by itself, also with the switch off: it widens the touch area of small
icons to 48dp, for example, and reads the texts inside of a button as one.

The original app from 2018 was two branches, one with accessibility and one without. The last
versions of it are in the tags `manual-final` and `manual-final-without-accessibility`.

## Live weather

The `australia` flavor loads live data from [OpenWeather](https://openweathermap.org) and needs a key
of your own. The free plan is enough.

1. Sign up at https://home.openweathermap.org/users/sign_up and copy the key from *My API keys*. A new
   key can take up to two hours to start working.
2. Add it to `local.properties`, which is not in git, or set the environment variable
   `OPENWEATHER_API_KEY`:

   ```properties
   openweather.apiKey=your key
   ```
3. `./gradlew installAustraliaDebug`

Without a key the app builds too, and says what is missing. The key ends up inside of the APK, where
it can be read, so do not publish one with a key that matters.

The app uses the current weather, the forecast in three-hour steps, which it sums up as days in the
time zone of the place, and the geocoding calls. It loads a place at most once in ten minutes, as
OpenWeather asks.

## Features

- Search by city, zip code (`2000, AU`; without a country it is the one of the device) or coordinates
  (`-33.867, 151.207`), or use the location of the device.
- Recent places, which can be deleted and brought back. The last one is loaded at the start.
- Celsius or Fahrenheit.
- Four home screen widgets: small or big, white or black text. They are updated once an hour.
- The last known weather is shown with its age when there is no connection.

## Permissions

| Permission | Why |
|---|---|
| `INTERNET` | To load the weather |
| `ACCESS_COARSE_LOCATION` | For "Use my location" only, and only asked for when it is tapped. The approximate location is enough for the weather. |

WorkManager, which updates the widgets, adds a few that need no consent, such as
`RECEIVE_BOOT_COMPLETED`. Searching always works without the location.

## Code

Kotlin and Jetpack Compose, one activity, one view model. Android 6 and later.

- `data`: OpenWeather, the database, the settings. `Problem.kt` lists everything that can go wrong,
  with its message and what the user can do about it.
- `location`: where the device is.
- `ui`: the screens. `ui/accessibility` is described above.
- `widget`: the home screen widgets.
- `src/mock` has the sample data.

`./gradlew test` runs the tests. `AccessibilityTest` checks what a screen reader gets in both
versions, and that the switch can always be found.

Recent places and settings of version 2 of the app are kept.

Weather data provided by [OpenWeather](https://openweathermap.org).
