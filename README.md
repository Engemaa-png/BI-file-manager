# FileFlow

An Android file manager: browse the folders you grant, organise files, and work with ZIP archives.
Kotlin, Jetpack Compose, Material 3. Built from the FileFlow PRD.

## What this release does

- Asks for one folder through the Android system picker and remembers it.
  The app sees only inside the folder you granted: no broad storage
  permission, no internet permission, no account.
- Browses that folder in a list or a grid.
- Sorts by name, size, type or date, ascending or descending, with folders
  kept on top.
- Shows breadcrumbs, so you can jump back up the tree.
- Creates folders, renames, copies, moves, deletes, opens files in other
  apps and shares them through the Android share sheet.
- Multi-select with select all, and a clipboard that survives navigating to
  another folder.
- Creates a ZIP from the selection, and extracts a ZIP into a new folder
  next to it.
- One Material 3 theme that follows the system light/dark setting.

Deleting asks first and says plainly that the files leave the device.

## What it does not do yet

Deliberately left for later, in this order:

- Operation journal and crash recovery (the PRD's write-ahead style log)
- Favourites, bookmarks, tags and collections
- The theme editor and custom icons
- Search, indexing, automation, SFTP, plugins
- Release 2 and later from the PRD

## Modules

Each piece stands alone and can be tested or replaced on its own.

| Module | What it holds |
| --- | --- |
| `core:model` | Domain types, name rules, sorting. No Android dependency. |
| `core:storage` | The storage provider contract every source implements. |
| `core:operations` | Copy, move, delete, rename, create folder, streamed. |
| `core:archive` | ZIP reading, extraction and creation, with safety limits. |
| `core:storage-android` | The Storage Access Framework provider and saved grants. |
| `feature:browser` | The Compose browser screen and its view model. |
| `app` | Application shell, theme, navigation, Android intents. |

The domain and engine modules are plain Kotlin, so their tests run as JVM
tests with no emulator.

## Build and test

```sh
./gradlew test           # unit tests
./gradlew assembleDebug  # debug APK at app/build/outputs/apk/debug/
```

Requires JDK 17 and the Android SDK for API 35. The Gradle wrapper pins
Gradle 8.9.

## Continuous integration

`.github/workflows/android.yml` runs on every push:

1. unit tests
2. debug APK build
3. the APK is uploaded as the `fileflow-debug-apk` artifact on the run page
4. on `main`, a rolling `latest` release is refreshed with the same APK, so
   there is one stable download link

The APK is debug-signed on purpose, so it installs on a phone without a
keystore. A release build needs a keystore you control.

## App identity

The application id and the visible name live in `gradle.properties`
(`fileflow.appId`, `fileflow.appName`). Changing either is a one-file commit.
