![TaskWright: a free, open-source Android app with no ads, no paywalls and no account. In development.](assets/banner.png)

# TaskWright

A free, open-source to-do list and planner for Android, part of [Plainwright](https://plainwright.app): everyday apps with no ads, no paywalls and no account.

> **Status: in development, version 0.5.0.** Signed APKs are on the [Releases](https://github.com/Plainwright/taskwright/releases) page. Tasks, lists with sections, a board view, your own order, due dates and times you can type in the title, reminders with snooze, repeating tasks, labels, priorities, Today, Upcoming, search, the Trash, a backup file, importing from Todoist, home-screen widgets and sharing work, laid out the way Todoist users know. The features below are the plan for Plainwright 1.0 and may change before release.
> To hear when it's out, join the list at [plainwright.app](https://plainwright.app/#join).

TaskWright keeps your to-dos, due dates and reminders in one place. Today shows what needs doing now; Upcoming shows the week ahead.

It's an alternative to apps like Todoist, TickTick.

## Planned features

- Lists, with an Inbox ready from the start, and sections inside them
- Your own order, by dragging
- Due dates and times, priorities and sub-tasks, and typing "tomorrow 5pm" in the title
- Labels, to group tasks from different lists
- Repeating tasks (every day, every Monday and Thursday, every month, or every few of those)
- Reminders that ring on time, several for one task, even after the phone restarts, and snooze
- A backup file you keep yourself, and restore by merging or replacing
- Today and Upcoming views
- Board view: drag cards between columns
- Import from Todoist
- Home-screen widget and search

## Permissions

Only what reminders need, and never internet access:

- **Notifications** (Android 13 and newer): asked the first time you set a reminder, never before and never twice.
- **Alarms & reminders**, so reminders ring on the minute: Android 9 to 11 don't need it and Android 12 and 13 allow it from the start. On Android 14 and newer, TaskWright explains it once, the first time you set a reminder, and offers to open the page where you allow it. Without it, reminders still come, up to about an hour late.
- **Run at startup**: granted when installed, never asked, so reminders are set again after the phone restarts.

Backups need no permission: you pick where the file goes, and which file to restore, in Android's own file picker.

## Requirements

Android 9 or newer.

## Build it yourself

You need JDK 17 and the Android SDK (Android Studio includes both).
The shared Plainwright code lives in the `common/` folder as a git submodule, so clone with `--recursive`:

```
git clone --recursive https://github.com/Plainwright/taskwright.git
cd taskwright
./gradlew assembleDebug
```

On Windows use `gradlew.bat assembleDebug`. The app is written to `app/build/outputs/apk/debug/`.
If you cloned without `--recursive`, run `git submodule update --init` first.

`./gradlew assembleRelease` builds the smaller release version. Without a signing key it makes an unsigned APK in
`app/build/outputs/apk/release/`, which is how F-Droid builds it too. Signed releases use the project's own key, which
is never in this repo: Gradle reads where it is and its passwords from four Gradle properties or environment
variables, `PW_KEYSTORE_PATH` (the full path to the keystore file), `PW_KEYSTORE_PASS`, `PW_KEY_ALIAS` and `PW_KEY_PASS`.

Every push and pull request is also built, tested and linted on GitHub Actions; the debug APK is attached to each run.
Pushing a version tag such as `v0.1.0` drafts a GitHub release with the signed APK and its SHA-256 checksum.

## How it should feel

TaskWright should feel familiar to anyone coming from Todoist or TickTick: the buttons are where your thumb expects them.
[docs/FEEL.md](docs/FEEL.md) lists what we keep, what we leave out on purpose, and how that page was written without copying anyone.

## What changed

See [CHANGELOG.md](CHANGELOG.md). Each version lists what was added, changed and removed.

## Guide

How to use it, step by step: [plainwright.app/guide#taskwright](https://plainwright.app/guide#taskwright)

## Licence

TaskWright is free software under the [GNU General Public License v3.0](LICENSE).

## Contact

hello@plainwright.app
