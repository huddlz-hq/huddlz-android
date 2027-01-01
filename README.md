# huddlz for Android

The native Android app for [huddlz](https://huddlz.com), written in Kotlin and
Jetpack Compose. It uses the same public API as the
[iOS app](https://github.com/huddlz-hq/huddlz-ios).

## What it does

- **Discover**: browse and search upcoming huddlz, and filter by place, date and
  type.
- **huddl page**: when, where, who hosts it and what it is. Open the place in a
  maps app, join online, add it to a calendar, or share it.
- **RSVP**: say you're going, cancel, or join the waitlist of a full huddl. Once
  you're going, see who else is and what the organizers have said.
- **Groups**: find groups, see what they have planned, and join or leave them.
- **Agenda**: what you're going to or waiting for, day by day.
- **Account**: sign up, sign in, reset a password, change your display name, or
  delete the account.
- **Report and block**: from any huddl or group, with a list of people you
  blocked.

Running groups and huddlz, messages, and notifications are only on the website
for now.

## Run it

You need the Android SDK and the Java version in [`.mise.toml`](.mise.toml).
On Linux or macOS, without Android Studio:

```sh
brew install --cask android-commandlinetools
mise install
echo "sdk.dir=$(brew --prefix)/share/android-commandlinetools" > local.properties
./gradlew installDebug
```

Gradle downloads the rest of the SDK. Android 8 (API 26) is the oldest version
the app runs on.

A debug build talks to huddlz.com. To use a huddlz server on your computer:

```sh
adb reverse tcp:4000 tcp:4000
./gradlew installDebug -PhuddlzApi=http://localhost:4000
```

Release builds always use huddlz.com.

## Test it

```sh
./gradlew testDebugUnitTest
```

The tests run on your computer in seconds, with no phone or emulator.

## How it fits together

- `data/`: the API client, the saved sign-in, and `Huddlz`, which makes every
  request as whoever is signed in.
- `discover/`, `huddl/`, `groups/`, `agenda/`, `account/`, `moderation/`: one
  folder per part of the app, with a view model for what each screen shows.
- `ui/`: the theme, how times read, and pieces more than one screen uses, such
  as `Pager` for lists that grow and `Form` for anything people submit.

The look follows the website. The colors in `ui/Theme.kt` come from the theme
tokens in huddlz's `assets/css/app.css`.

The typeface is [Archivo](https://github.com/Omnibus-Type/Archivo), under the
[SIL Open Font License](licenses/Archivo-OFL.txt). Icons are
[Material Symbols](https://fonts.google.com/icons), under the Apache License 2.0.
