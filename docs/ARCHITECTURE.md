# Catfe: how the code is put together

Catfe is an Android file manager in Kotlin and Jetpack Compose. It browses internal storage, a
folder Android granted it, and SFTP servers through one screen, and it keeps its own bin,
search index, tags, collections, history and automations on top of that.

This file is the map. Two more sit beside it:

- [architecture/how-a-screen-works.md](architecture/how-a-screen-works.md) - one tap, followed
  from the finger to the pixels, and the ports that keep the screen out of Android.
- [architecture/folders.md](architecture/folders.md) - what each folder holds, and where a new
  file goes.

## The shape in one picture

Eleven Gradle modules, in three rings. Dependencies only ever point inward.

```
        app  ──────────────────────────────┐
         │                                 │
         ▼                                 │
   feature:browser ──┐                     │
         │           │                     │
         ▼           ▼                     ▼
   core:operations  core:archive  core:bin  core:index  core:automation
         │           │              │          │            │
         ▼           ▼              ▼          ▼            ▼
      core:storage ─────────────────────────────────────────┘
         │
         ▼
      core:model
```

`core:storage-android` and `core:storage-filesystem` are the two rings that touch the device:
they implement `core:storage`'s provider interfaces with the Storage Access Framework and with
`java.io.File`. Only `app` depends on them.

## What each module is for

| Module | Holds | Must not hold |
| --- | --- | --- |
| `core:model` | Plain data and rules with no Android in them: `StorageFile`, `SortSpec`, `OperationReport`, `RecoveryRules`, name and size formatting. | Anything that needs a `Context`. |
| `core:storage` | The `StorageProvider` contract and the errors a provider may raise. | An implementation of it. |
| `core:storage-filesystem` | The provider over `java.io.File`, plus `AllFilesAccess` and the device's known folders. | UI, or another provider. |
| `core:storage-android` | The provider over the Storage Access Framework, and the store of granted folders. | UI, or the file-system provider. |
| `core:operations` | The engine that runs copy, move, delete, rename, compress and extract over any provider, with conflict handling and a report of what happened. | Knowing about screens, folders, or the bin's UI. |
| `core:archive` | Zip and 7z reading and writing, passwords, conflict defaults. | Knowing about the browser. |
| `core:bin` | What a deleted file becomes, how long it is kept, and how it is put back. | Android UI. |
| `core:index` | The search index: what a document holds, how it is queried. | Where the index is stored. |
| `core:automation` | Rules, conditions, actions, runs, reports and templates as data and rules. | Running anything, or reaching a device. |
| `feature:browser` | The browser screen: its state, the actions it can take, the view model that owns the state, every dialog it opens, and the ports it needs from the app. | `Context`-bound stores, Android storage providers, the automations engine. |
| `app` | The Android shell: activity, theme, language, every store that writes to the device, the SFTP client, the automations runner and its notifications, settings screens, and the wiring that builds the browser. | Business rules that belong in `core`, or screen layout that belongs in `feature:browser`. |

The rule behind the split: `core` is testable on the JVM with no Android, `feature:browser`
draws and decides but asks for everything it cannot do itself, and `app` is the only place that
knows what a device is.

## Where a new thing goes

- **A new screen or dialog inside the browser** - `feature/browser`. It reads
  `BrowserUiState` and calls `BrowserActions`; it does not reach for a store.
- **A new setting that has to be remembered** - the interface goes in `feature/browser`
  (`*Repository`), the implementation that writes it goes in `app` (`*Store`), and the view
  model takes the interface. `SortStore` and `SortRepository` are the smallest example.
- **A new operation on files** - the rule goes in `core:operations` or `core:model`, not in the
  view model. The view model asks for it and words the result.
- **A new kind of file the app can read** - `core:index` for what is inside it, and the icon
  and preview code in `feature/browser`.
- **A new automation action or condition** - `core:automation` for what it means and whether
  it is allowed, `app/AutomationRunner` for doing it on a device.
- **A new string the user reads** - a resource in the module that draws it, in `values`,
  `values-ar` and `values-de`. Never a literal in Kotlin; see the audit list in the repo
  history for what that looks like when it slips through.
- **Something only the device can answer** (a permission, a notification, a share, an SFTP
  session) - `app`.

## Tests

| Where | What |
| --- | --- |
| `core/*/src/test` | Rules and engines, on the JVM. No Android. |
| `feature/browser/src/test` | State changes and formatting, with the browser's own fakes. |
| `app/src/test` | Stores, backup, automations, language - Robolectric where a `Context` is needed. |
| `app/src/testDebug` | `ScreenShotsTest`: draws real screens at a phone's size in English, Arabic and German and keeps the pictures as CI artifacts. |

CI runs `test` and `assembleDebug` on every push and uploads `Catfe-debug.apk` and the
screenshots. There is no emulator, so a picture of a screen is the only evidence of how it
looks, and it is drawn by the same Compose code the phone runs.

## Language

The app speaks English, Arabic (MSA) and German. Arabic is right to left, and three things bite
in it: a count of two takes the dual (`عنصرين`, not `عنصران`), a plural needs all six forms, and
a path or a file extension must be drawn left to right even in a right-to-left paragraph.
`app/LanguageStore` holds the mechanism; the resources hold the words.
