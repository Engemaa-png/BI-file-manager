# Catfe

An Android file manager. Kotlin, Jetpack Compose, Material 3.

Catfe browses your storage, moves and organises files, and works with archives: it reads ZIP,
7z, tar and RAR, writes ZIP, 7z and tar, opens a split set from any of its parts, and opens a
password-protected archive. There is no account and no service behind it, and nothing about your
files leaves the phone on its own. The app does hold the network permission,
because two features you start yourself need it: dialling an SFTP server you
saved, and reading a templates repository you point it at. What that permission
is used for, and every place a connection can open, is listed under "Network"
below.

This is an early build. Everything under "What works today" is implemented;
everything else is listed as not built yet. If you are here to try the app, read
[the tester walkthrough](docs/testing.md) first: it goes from installing it to what should happen
when you press each thing.

## Contents

- [What works today](#what-works-today) - every feature, by topic.
- [Install the release build](#install-the-release-build) and
  [Install the debug build](#install-the-debug-build).
- [Build it yourself](#build-it-yourself), [Signing and versions](#signing-and-versions).
- [Module layout](#module-layout), [Tests](#tests), [Not built yet](#not-built-yet).
- [Changelog](CHANGELOG.md), [Licence](#licence) and
  [Third-party notices](THIRD-PARTY-NOTICES.md),
  [the tester walkthrough](docs/testing.md), [the round-by-round log](docs/rounds.md).
- [Testing on a phone](#testing-on-a-phone), [Two editions, one repository](#two-editions-one-repository),
  [Network](#network), [Backups](#backups), [All files access and Google Play](#all-files-access-and-google-play).
- [Screen smoke tests](#screen-smoke-tests), [Continuous integration](#continuous-integration),
  [App identity](#app-identity).
- The rule format and how the code is arranged: [CatScript](#catscript) and the sections after it.

## What works today

Everything below is in the app. Anything that is not is under "Not built yet", and the reasons
for the way things are are in [the round-by-round log](docs/rounds.md).

### Opening a file from another app

Catfe registers for archives, text and its own rule files, and also for any file at all, so it
appears in Android's open-with list. What a file is, is decided from its first bytes and not
only from its name: a ZIP, 7z, tar or RAR is recognised by its own signature, text is recognised
by having no binary bytes in it, and a `.cat` is a rule whatever its type claims. An archive
opens in the archive place and is listed; a text file opens in the editor; a rule opens in the
automation editor; a file of a kind the app cannot show says which kind it is rather than
failing. Nothing is copied into the app and nothing is unpacked to open it. What happened on the
way in is written down and can be read under Settings, in "Opening from other apps", which is
how a hand-over that lands on the wrong screen can be described afterwards.

### Access to storage

With Android's All files access permission, Catfe browses internal storage and a mounted SD card
directly, the way a file manager on a computer does, with shortcuts to Downloads, Documents,
DCIM, Pictures, Music and Movies at the top of the list. If that permission is refused, the app
still works inside one folder picked in the system picker and remembers it across restarts. If
Android takes a saved folder's permission away, the app says which folder is out of reach and
offers to pick it again, use all files access instead, or forget it. Switching between the two
modes is in the side sheet.

### Browsing

List and grid layouts, whichever was used last. Breadcrumbs above the list, the system back
gesture, and an up-one-level control. The app opens where it was left: the folder is remembered
per storage. Hidden files are off the list until asked for. A folder that is empty, and one that
cannot be opened, keep their buttons on the screen and their message scrolls when it is taller
than the space.

Up to five tabs, with a strip above the list to switch between them, and two folders side by
side from a small tablet up. Tapping a row opens it, a long press opens the action list, and the
menu for one item rises from the bottom edge as a sheet.

### Sorting, dragging and manual order

Sorting by name, size, type or date, ascending or descending, and Manual, which is an
arrangement he sets himself. The sort is one choice for the whole app; a manual arrangement is
saved per folder. Dragging works in both layouts: the row or tile follows the finger, the list
scrolls when a drag reaches an edge, and every place a movement earns is taken at once.

### Selecting and the clipboard

Multi-select with select all, and a selection that is not one folder's: he can pick in one
folder, walk to another and pick again. With something selected the row above the list becomes
the selection bar, and which actions it offers is chosen in Settings. The clipboard holds a copy
or a cut across navigation. Pasting into a folder that already holds the name asks first, and
that question can compare the two files if they are text.

### File operations

Create a folder or an empty file from the New button. Rename, delete, open in another app, share
through the Android share sheet, copy the path. Files stream in 64 KB chunks, so a large file is
never loaded into memory, and a running copy, move, archive or delete shows a percentage when
the total size is known. A move copies first and deletes the source only after that item copied.
A batch reports per-item results, so a partly failed batch says which items failed and why.
Deleting asks first and says plainly that the files leave the device.

### Undo, history and the journal

Every copy, move, delete, rename and archive is written into an operation journal before it
starts and closed however it ends, including when the storage layer throws. If the app was
killed mid-operation, the next launch offers to finish it or keep what finished, and never
describes an interrupted operation as done. History is a page of its own: each operation with
what it touched, when, and whether it can still be undone, with Undo beside the ones that can,
a redo that lasts five minutes, and saved and hidden rows. It carries its own two choices,
whether new operations are recorded at all and how far back the list remembers. Rows are stored
as facts, not sentences, so the page writes them in the language that is on.

### The bin

Off until it is turned on, with its own section in Settings: one switch, the period, and what
the bin holds. A delete with the bin on copies the file in and then removes it from where it
was; a move and a rename leave a note instead of copying anything. The bin is a place of its
own, opened from the side sheet, where items can be restored or removed for good. Deleting
inside a collection takes the pointer away and leaves the file alone.

### Preview, compare and the editor

A picture is shown in place, text from the start of the file, and an archive as a place to walk
inside without unpacking it. A file inside an archive opens on its own, including inside a RAR
and inside a password-protected archive. Compare shows two text files as one column with a sign
on every line that differs, and takes more than two, measuring everything against the first. A
text file opens in a page of its own and is edited there.

### Tags, favourites and bookmarks

An item's menu has a Tags entry and an Icon entry. The Tags page lists every tag with how many
files carry it, and the tag filter above the list offers only tags something in the folder
actually carries. Favourites pin a folder into the side sheet, with the device's own folders
there without being asked for. A single file can be bookmarked. Custom icons can be one of the
built-in set or a picture of his own, which is copied into the app's storage.

### Collections

A collection is a named set of shortcuts to files from different folders, so one thing can sit
in several collections without being copied. A collection opens as a place of its own, with its
name in the breadcrumb, a way back to where it was, and its own folder. A whole selection goes
into a collection in one action, and a pointer follows its file when that file is moved or
renamed.

### Tools

From the hammer in the top bar, working on the current folder: SHA-256 of one file or a list,
empty folders, largest files by a size he types in KB, MB or GB, duplicates, and Space, which
draws a treemap of what is using the room. Each tool opens as a page of its own. Every scan is
bounded and says when it stopped early.

### Search

The search field takes words, filters (`type:image`, `tag:work`, `in:DCIM`, `ext:pdf`), and a
path: a word searches, a path goes there. A search reaches the current folder and everything
under it, and one tap widens it to the whole storage. The scan runs live and says how far it has
got. Results come back best first, each says why it is there, and one that came from an index is
checked against the device before it is opened. A question he runs often can be saved as a chip.

### Index groups

Indexes are named groups rather than one index of everything. A group's scope is what he picks,
optionally limited to kinds of file, and its update is manual or automatic. A build runs on its
own, walks with the same depth and entry limits the live scan has, skips a folder it cannot read
and carries on, and replaces that group's rows in one transaction. A build says what it changed,
and a group set to automatic is rebuilt when the app opens if its period has passed or by a
clock. Index groups are reached from Settings and from the side sheet, and both edit the same
groups.

### Archives: what the app reads and writes

It reads ZIP, 7z, tar and RAR, and writes ZIP, 7z and tar. RAR is read only: the app has no
writer for it. A compressed file opens as a place to walk, with the folders inside it, the counts
and sizes it adds up to, its own CRC-32 and SHA-256, and a search inside it.

A ZIP and a 7z can be written with a password; tar cannot, and choosing tar takes the password
and level controls away rather than offering a button that does something else than it says. A
protected ZIP is recognised from its own headers before anything is taken out of it.

RAR is read through the extras folder, because the library that reads it is under the UnRAR
licence. A build without that folder has no RAR and says so when a `.rar` is opened, instead of
calling the file damaged. RAR4 is what the app reads: RAR5, which is what WinRAR writes by
default now, cannot be opened at all, and the app reports it as damaged. See "Not built yet".

### Archives: creating, extracting and inspecting

Compress the current selection, with the format, the level, whether what goes in is wrapped in a
folder, the exceptions, the split size and the name, all coming from the Archives section of
Settings so the same answers are not chosen again every time. Extraction opens a screen of its
own first: the folder name, a size limit with what happens past it, and what to do about a name
that is already taken. Entry paths are checked before anything is written, so an archive cannot
write outside the folder it is being unpacked into, and a link inside one is refused rather than
followed.

Deleting after a success is a switch set before the work, on the creation screen and on the
extraction screen. It only acts on a proved result: the originals go only when the new archive
is read back and holds every entry that went into it, and the archive goes only when every entry
came out whole. A failed check, a partial extraction and one stopped at the size limit delete
nothing and say why. After an extraction the screen says where the files went and offers to open
that folder.

### Split archives

A split ZIP is numbered volumes ending in `.z01` with the last one carrying `.zip`, which is the
shape WinRAR and 7-Zip both open; a split 7z or tar is plain byte ranges ending in `.7z.001` or
`.tar.001`. Tapping any part finds the others in the same folder, reads them in order joined as
they stream, and names a part that is missing before reading anything. A part handed over alone
by another app says the other parts are not beside it.

### Automations

Rules live in Settings, in three tabs: the rules, the templates, and the script. A rule is a
condition and a list of actions, and it can be written three ways that share one stored shape:
the visual builder, a template, or CatScript. No rule deletes a file: a delete puts the file in
a queue he answers. A rule can be tried before it is trusted, on a folder it does not watch, and
the dry run says why each file matched. One run at a time goes through one gate, and the section
says which rule holds it.

Triggers: by hand, at a time, every so many hours, when a watched folder changes, while
charging, when storage runs low, when a folder holds more than a number of files, and when an
index scan finishes. Actions: move to the bin, delete, rename, copy, move, tag, favourite,
collect, compress, extract, notify, report and rebuild an index group.

Every run is written down: what matched, what was done, what was refused and why, how long it
took. The runs screen adds them up per rule, a run can be shared as text, and the summary can be
written into a folder on a clock. A folder a rule cannot read is refused by name, never read as
empty. A copy is read back before the original is deleted for good.

### SFTP

Saved servers in Settings, with the password sealed under a key in the Android Keystore and a
private key kept the same way. "Check the address" reads the server's SSH banner and "Test" signs
in and lists the top folder. A server opens as a place to browse, with its own Disconnect and a
way back to internal storage, and a folder it should open on can be named. Files can be copied
or saved to a server. Every wait has an end, and a refusal, a changed key, a timeout and a
dropped connection each get their own sentence.

### The secret folder

A folder can be hidden from the side sheet: its contents move into the app's own storage, the
path is replaced by a marker, and it is opened with a passphrase kept as a salted hash, never as
a phrase. A hidden folder he has opened is a screen of its own. Hidden folders are listed in
Settings under "Hidden folders". It encrypts nothing, which is why the app calls it hidden and
never secure.

### Themes and appearance

The mode (follow the device, light or dark), the accent colour with a contrast check, the text
colour, the font family, the surface behind the list, transparency, the file menu's colours,
the settings screen's own colours, icons for whole kinds of file, and a background picture with
its own dimming control. Each part is edited in the theme editor with Old and New side by side,
nothing reaches the app until Save, and themes can be kept by name.

### Language

English, Arabic and German, from Settings. Arabic turns the whole interface right to left, and
counts use Arabic's own dual and plural forms. What went wrong is said in the language that is
on: the core names the kind of failure and the screen writes the sentence.

### Settings, section by section

Settings is a short list of sections: appearance and themes, what a row shows, the side sheet's
own lines, the selection bar's actions, sorting and view, hidden files, history, the bin, the
archives, index groups, automations, SFTP servers, hidden folders, backup, extras, the guide,
the version, and the trace of files opened from other apps.

### Backup and restore

A backup is a zip holding a json entry and the pictures used for icons. He ticks the parts he
wants: themes, automations, index groups, and the rest. Bringing one back lists the parts it
holds and lets him tick what to restore. A backup never holds a password, a private key or a
key passphrase.

### Launcher shortcuts and the guide

A long press on the app icon offers Search, Index groups and Automations. The guide is the last
line in Settings and covers every button and feature the app has, in all three languages.

### What it looks like

Every run of the continuous integration workflow renders the app's screens under Robolectric and
uploads them as the `screenshots` artifact on the run page
([the run for this release](https://github.com/Engemaa-png/BI-file-manager/actions/runs/53222920929)).
They are pictures of the real composables, not mockups, and each one comes with the colours it
paints and its contrast ratio printed in the test log. The artifact expires after 90 days;
pictures checked into the repository are still to come.

### When something goes wrong

If the app stops before it can show anything, it writes the trace to its own storage and shows it
on the next launch in the phone's language, with what the app was when it stopped: the build,
the Android version, the maker and model of the phone, and the language it was carrying. The
newest three are kept. A folder that cannot be read, a file that cannot be written and a server
that does not answer each say which and why rather than failing quietly.

## Install the release build

1. On the phone, open the release:
   https://github.com/Engemaa-png/BI-file-manager/releases/download/latest/Catfe.apk
2. Android will ask to allow installing from this source, because the APK does
   not come from Play. Allow it for the app you are opening the file with.
3. Open Catfe and grant All files access on the settings screen it sends you
   to, or choose a single folder instead.

The release is `com.filemanager.catfe` at version 0.3.0, signed with the same key
as the debug build, so a later release installs over this one. It does not
replace the debug build: that one is `com.filemanager.catfe.debug` and they sit
side by side as two separate apps with separate data. Minification is off in the
release, so it behaves exactly as the debug build does.

## Install the debug build

1. On the phone, open the latest build:
   https://github.com/Engemaa-png/BI-file-manager/releases/download/latest/Catfe-debug.apk
2. Android will ask to allow installing from this source, because the APK does
   not come from Play. Allow it for the app you are opening the file with.
3. Open Catfe and grant All files access on the settings screen it sends you
   to, or choose a single folder instead.

Notes:

- The build is signed with the app's own key, so a newer build installs over an
  older one. See "Signing and versions" below.
- It needs Android 8.0 (API 26) or newer.
- The package is `com.filemanager.catfe.debug`. The `.debug` suffix is what lets
  it sit next to the release build instead of replacing it, and why the two do
  not share data.
- The application id is provisional. Changing it later makes Android treat the
  app as a different app, so you would uninstall the old one.

## Build it yourself

Requirements: JDK 17 and the Android SDK for API 35. The Gradle wrapper pins
Gradle 8.9, so no local Gradle install is needed.

The build has to be told where the Android SDK is, or it stops with "SDK location not found".
Either set `ANDROID_HOME` (or `ANDROID_SDK_ROOT`) to the SDK folder, or write a `local.properties`
in the project root with one line:

```properties
sdk.dir=/path/to/Android/Sdk
```

`local.properties` is ignored by git, so a fresh clone does not have one. On a machine with a
recent Android Studio it is written for you the first time the project is opened.

```sh
./gradlew test            # unit tests, all modules
./gradlew assembleDebug   # debug APK in app/build/outputs/apk/debug/
./gradlew assembleRelease # release APK in app/build/outputs/apk/release/
```

The debug APK is signed with the app's own key when `keystore.properties` is present, and with
the standard debug key when it is not. The release build needs `keystore.properties` to be
signed at all: without it the release APK comes out unsigned and Android will not install it.
Copy `keystore.properties.example` to `keystore.properties` and fill in the path to the keystore
and its three passwords; the key itself is not in this repository (see "Signing and versions").

The two builds are two different apps on the phone. The debug build is
`com.filemanager.catfe.debug` and the release is `com.filemanager.catfe`: they install side by
side and share nothing, so settings, themes, servers, rules, the index and the bin do not carry
from one to the other. If you want the app to try, install the release from the link under
"Install the release build" rather than the APK CI uploads to a run page: that one is signed with
a throwaway key and will not install over anything.

One note for a small machine: the Gradle daemon has been killed while running the tests and
while dexing a release build on a low-memory host. `--no-daemon --max-workers=2` with a smaller
heap is what got a release build through here:
`./gradlew :app:assembleRelease --no-daemon --max-workers=2 -Dorg.gradle.jvmargs="-Xmx1200m"`.

## Signing and versions

Every build published on the release carries the same signature, so Android
accepts it as an update of the build already installed instead of asking for an
uninstall first.

- The key is a keystore file on the machine that signs builds. Its path and its
  passwords live in `keystore.properties` next to the project. Git ignores that
  file, and the key file too, so neither the key nor its passwords are in this
  repository, in the README or in a build log.
- `keystore.properties.example` shows the four values the build reads. Copy it
  to `keystore.properties` and fill it in on a machine that has the key. With no
  `keystore.properties`, the build falls back to the standard debug key.
- A locked copy of the key is committed as `signing/catfe-signing.jks.enc`, so
  the key does not exist only on one machine. It is encrypted, and the
  passphrase that opens it is held separately, outside this repository; the
  keystore password is a second secret on top of that. `signing/README.md` says
  what the file is and how to open it.
- `versionCode` rises by one on every commit, and the last number of
  `versionName` rises with it: 0.1.1, 0.1.2, 0.1.3. Android refuses an update
  whose `versionCode` is not higher than the installed one, so this is what
  makes an update install in place. The first two numbers stay put.
- The first build signed with this key needed one uninstall of an earlier build,
  because those were signed with a throwaway key that no longer exists. Every
  build after that installs over the last one.

## Module layout

Each module owns one concern and can be read, tested or replaced on its own.
The domain and engine modules are plain Kotlin with no Android dependency.

| Module | What it owns |
| --- | --- |
| `core:model` | Domain types, file name rules, sorting, accent colour maths, operation result types. |
| `core:storage` | The storage provider contract every source implements. |
| `core:operations` | Copy, move, delete, rename, create folder and create file, streamed, with per-item results. |
| `core:archive` | ZIP, 7z and tar reading and extraction, ZIP, 7z and tar creation, password-protected archives, split sets and the naming of their parts, reading one entry out of an archive, the archive inspector's counts, and the path and size safety limits every read answers to. |
| `core:bin` | The recycle bin's rules and the keeper that writes an item in, gives it back and sweeps out what is past its period. |
| `core:secret` | A hidden folder: the folder he hid, its passphrase kept as a salted hash and never as a phrase, its files kept in the app's own storage, and the reveal that writes them back where they came from. It encrypts nothing, which is why the app calls it hidden and never secure. |
| `core:automation` | Automation rules without a screen: the rule and its condition blocks, the eight triggers (run by hand, a time once, every so many hours, when a folder changes, while charging, when storage is low, when a folder holds more than a number of files, when an index scan finishes), the matching, the bin and permanent-delete conditions, the copy guard that stops a copy rule feeding itself, the copy-once memory, the open action list each action declares its own fields and checks for, the bounded walk over a rule's folders, and the checks that keep an unusable rule from being saved. |
| `core:index` | The search indexes: what an entry is, what a group covers, how a query matches, when a group is due to rebuild, the rules for naming a group, how a smart scan orders the groups and counts what it found, and the rule that a hit is checked again before it is opened. |
| `core:storage-android` | Storage Access Framework provider and the saved folder grants. |
| `core:storage-filesystem` | Direct filesystem provider for All files access, storage roots and the permission check. |
| `feature:browser` | The Compose browser screen, its view model and its dialogs. |
| `extras` | The full edition's extras: the RAR reader (read only, under the UnRAR licence) and the list of extras the Extras section shows. The simple edition is this repository with the folder deleted, so nothing else may refer to it by name. |
| `app` | Application shell, theme, access screens, Android intents and wiring, the bin's own store (an SQLite index and payload files under the app's files directory), the search index's table and its build, and the bridge that hands the index to the search screen. |

## Tests

```sh
./gradlew test
```

Unit tests cover the pure modules: file name rules, the extension-to-type
table, the accent colour maths, every sort field and direction including the folders-first grouping, the
provider contract defaults, the operation engine (streamed copy, conflict
policies, folder recursion, move safety, partial failure, byte progress, and
creating an empty file), the icon rules (item over an extension, providers kept
apart, folders as the empty extension), the search kind rules (folders apart from files, kinds by
extension whatever its case), the text comparison (added, removed and unchanged lines, an
empty file, the line limit), the batch rename rules (the three placeholders, keeping the
extension, refusing a clash or an unusable name), the operation log rules (a
delete is never undoable, what undo
says it will do, the size limit and the newest-first order), the preview rules
(which files can be shown in the app,
and the size limits that keep a huge picture from being decoded), the tag rules
(what a tag may be called,
filtering by tag, tags kept apart per provider), the collection rules (one entry
in several collections, no duplicates, the same id under two providers), the file tools (SHA-256 against known digests, empty
folder, largest file, duplicate and storage scans with their caps and the rule
that a shared size alone is not a duplicate), and the archive layer (path traversal, entry and size
limits, a create-then-extract round trip, the wording of the details sheet including a folder's contents and the "at least"
wording of a partial count, and
the live search scan with its depth, entry and result limits, and the rule that
the manual order survives a sort change), the automation rules (a file inside a
watched folder and not one beside it, subfolders only when the rule allows them,
conditions joined by AND inside a block and blocks joined by OR, a negated block,
a rule with no conditions or no actions matching nothing, dates counted in days
and calendar months with a file of unknown age never matching, the copy guard
refusing a destination inside a watched folder, the eight triggers with a time
that does not exist or a zero interval refused, the bin condition matching only
files in the bin and the permanent-delete condition never matching because such
a file is gone, the copy-once memory that refuses a file this rule already
copied and keeps only its newest entries, and every problem a rule can have being
listed at once), the walk over a rule's folders (subfolders only when allowed,
a depth limit that stops short without pretending it finished, a file limit that
says the result was cut short, a folder that cannot be read skipped rather than
failing the walk, two spellings of one path walked once, and a file reached through
two watched folders listed once), the action list (six actions, only the permanent delete asking
for a warning, a copy that needs a full folder path, a rename that needs a
usable pattern, a report that needs a folder and a name, and an action from a
later version reported rather than dropped).
the surface colour (every preset keeping AA contrast for text on it, and an
extreme pick never flooding the list), the text colour (the same contrast rule,
so a pale pick on a pale background still reads), and the operation journal with
its recovery rules (an interrupted operation is never described as finished, a
choice the app cannot carry out is never offered, the counts it keeps, and the
retention rule that never drops an entry whose outcome is unknown), and the
treemap layout (proportional areas, the box filled, no overlaps, one item filling
it, nothing to draw).
That is 1,263 test methods today, counted in the source, and every run says how many cases it
actually ran. The counts by module: app 539, model 200, automation 180, archive 113, browser 98,
operations 65, index 23, bin 21, secret 14, storage 7, extras 3.

The Compose screens are covered by the render tests described under "Screen smoke tests", and
the Android-side providers are checked by hand on a device. Size is measured rather than assumed:
a search over a folder of five thousand entries, a forty-level deep tree, and an
index build of twenty-one thousand entries each run in a test that prints how long
it took and fails if it falls off a cliff. The index build is the exception: it
is plain logic over the storage contract and is tested against a fake storage,
including the scope it honours, a folder it cannot read, and both limits.

## Not built yet

Deliberately absent, so nothing here is mistaken for a promise:

- Asking what to do when a file's name is already taken, in the middle of a run. A rule
  that runs on its own has nobody to ask, so the choice is made on the rule before it
  runs rather than in the middle of it.

- An operation that carries on by itself after it was interrupted. The journal is written as
  an operation runs and afterwards says what state it was left in ("Interrupted while
  running", "Outcome unknown"), and the recovery notice offers "Finish it", which runs the
  operation again from the place it stopped; nothing resumes without that tap.
- A plugin system.
- RAR5. The app reads RAR4 and cannot read RAR5 at all: the library behind it refuses the newer
  format, from a stream and from a file alike, and WinRAR has written RAR5 by default for years.
  A RAR5 is reported as a damaged archive today, which is the wrong sentence for it. Reading it
  needs either a different library or the UnRAR code itself.
- Writing RAR. Reading it is all the app does with it: there is no writer, and the creation
  screen does not offer it.
- The other archive formats: LZH, CAB, ISO, XZ and the rest are not read at all.
- Glass effects and saved sets of themes. The accent colour, the three modes, a
  background picture, a surface colour for the list and item icons from the
  built-in set or from your own pictures are there; nothing deeper is.
- More triggers than the eight there are. A rule runs when he presses it, at a time of day,
  every so many hours, when a watched folder changes, while the phone is charging, when
  storage is low, when its folders hold more than a number of files, or when an index scan
  finishes; boot and network are not triggers, and they will not be.
- A simulation of what a rule would have done over a past period. The app keeps the last
  200 runs, not a year of file dates, so anything called a simulation would be a guess.
- Reports that leave the phone by themselves. A rule can write a report file as one of its
  actions, the summary can be written into a folder on a clock, and a run or the summary can
  be shared by hand; what is not built is a report the app sends somewhere - mail, a message,
  a server - with no one pressing anything.
- Two runs at once. Every run goes through one gate, deliberately, so parallel execution of
  independent rules is absent rather than unfinished.
- A compare-files option when a name is taken. The choice is leave it or rename the incoming
  one; comparing the two files is not built.
- Rules that depend on other rules, workflows with branches, and automation profiles. A
  saved template can be used, shared as a file and deleted, but not renamed or edited in
  place. A templates repository can be read but not written to, and private repositories
  are not supported: only a public one is read.
- Localisation of the screens named above as still saying their words in code: the sentence a
  run writes for itself about each file it touched (it is recorded in the run's own words, not
  the screen's), the notification and the storage-error sentences, and the summaries the
  history records. Everything else reads in all three languages.

## Looking at a screen without a phone
CI keeps the pictures a run renders: the workflow uploads `app/build/shots` as the
`screenshots` artifact, so a screen nobody can open on a phone can still be looked at after
a run, not only during one.


`ScreenShotsTest` draws the real composables under Robolectric's native graphics into PNGs
under `app/build/shots`, and prints three numbers for each: the colour the screen actually
paints most of itself with, the colour it writes in, and the WCAG contrast ratio between
them. A change to how something looks is then a picture and a number rather than a claim.

That is how the near-white page background was found: the theme set a cream background, but
with no picture chosen nothing painted it, so the window's own `#FAFAFA` showed through
every screen that did not paint one itself. The theme now paints its background itself, and
the measurement says the page is `#F8E9DE` with body text at 7.60:1 instead of white.

One note for whoever runs these: the SSH client registers a `java.nio` FileSystemProvider
through ServiceLoader, and that registration throws inside a unit-test JVM, which stops
Robolectric loading the font archive it needs. `app/build.gradle.kts` therefore leaves
`org.apache.sshd` off the test runtime; no test uses it.

## Testing on a phone

`docs/device-checklist.md` is the list to follow on a real device: what to press, in what
order, and what should happen. It covers the things a build and a test cannot prove - an
SFTP dial, a run that moves and then deletes, importing a template from the repository,
killing the app mid-run, the waiting list, and stopping a run.

## Two editions, one repository

The repository is the full edition. The simple edition is the same code with one folder deleted:
`extras/`. Nothing else in the build refers to that folder by name, so it is the whole difference
between the two, and the arrangement is deliberately boring - one top-level folder, a folder per
extra inside it, and a build that works whether or not it is there.

- `extras/README.md` says how it works and how to add an extra.
- `extras/plugins/<name>/` is one extra's description: a `README.md`. An extra that is not built
  yet still gets its folder with `Coming soon` on the first line, so the arrangement is visible
  before the work is. The one extra that is built is RAR, and its code is in
  `extras/src/main/kotlin/com/engemaa/fileflow/extras/`: `RarSupport` is the door the app looks up
  by name, and `RarArchive` is the reader behind it.
- `settings.gradle.kts` includes the `:extras` module only when the folder is here, and the app
  takes it as a dependency only when the module is here.
- The app reaches it through one reflective call in
  `app/src/main/kotlin/com/engemaa/fileflow/app/extras/Extras.kt`: a direct reference would stop
  the simple edition's build dead, and the point is that deleting the folder is a complete way to
  build the simple edition. When the folder is gone the list is empty, and the Extras section in
  settings says so rather than looking broken.
- The Extras section lists what this build carries and marks a placeholder `Coming soon`.

What the simple edition loses is RAR, and only RAR: it builds, browses, archives and extracts
everything else, and a `.rar` opened in it says that RAR is part of the full edition rather than
calling the file damaged. `extras/plugins/coming-soon/` is a placeholder, so the arrangement is
visible in a real build rather than only described here.

## CatScript

The third way into a rule, and the one that is text. `CatScript.read` in `core:automation` turns
a `.cat` script into the same `AutomationRule` the visual builder produces, so the three ways in
share one stored shape, one matcher, one planner and one approval: a second engine would be a
second set of safety rules, and that is how a rule language stops being safe.

```text
rule "APK قديمة" {
  when every week
  from "Download" recursive
  where ext == "apk" and age > 7d
  do quarantine
  do notify "{count} ملف اتنقل"
  limit 200
}
```

What it reads so far: `rule "name" {`, `when` (manual, every hour, every N hours, every day,
every week, on charge, on folder change, low storage, more than N files), `from "folder"`
followed by `recursive` or `flat`, `where` with `name`, `ext`, `size` (10mb, 500kb) and `age`
(7d, 2m) joined by `and`, `do` with quarantine, move, copy, rename, tag, favourite, collection,
zip, extract, notify and report, and `limit`. `do delete` is refused with the words for what to
do instead: no rule deletes, and deleting by hand happens in the bin.

The editor is its own place, opened from the automations section: a monospace field, the reader's
answer live under it - the problems at their line and column in red, or the rule it read with its
folders, conditions and actions - and a save that leaves the rule switched off and waiting for a
dry run, because a rule he has not seen work on his own folders is a rule he has not seen.

The language is declarative on purpose: no loops, no commands, no network, no permanent delete,
so a dry run can show everything a script could do. Every error carries the line and the column
and says what to type: a misspelled action is answered with "moev is not an action, did you mean
move?", an unknown field with the list of fields a rule can ask about, and anything the language
does not read yet says so rather than being read as something else.

## The guide

The automation part of the guide carries eight more entries, in all three languages: the three ways
in and the one engine behind them, the count that updates while he edits, that no rule deletes and
what the queue does instead, keeping one of each set, trying a rule on test data, the language
itself, what a script can and cannot do, and what the editor says when a script is wrong. They are
data in `Guide.groups` like every other entry, so the test that walks the guide checks them.

## One scroll container, never two

The script editor is drawn inside the settings column, which already scrolls, so it has no scroll
of its own and no `fillMaxSize`. A scroll container inside a scroll container is measured with an
infinite height and throws, which is what took the app down when the Script tab was opened on his
phone; the fix is the nesting, not a height.

## Folder names in the script editor

While a `from "` line is being written, the editor offers the folders that continue what he typed.
The list is read from the folder the path points into, so a suggestion is a path that exists; a
folder that cannot be read offers nothing rather than an invented name. Tapping one replaces what
he was typing with the whole path, so the line reads as a path rather than as a path glued to half
a word.

## From the rules to the guide

The automations screen carries a "How rules work" link that opens the guide's automations part,
so the explanation sits one tap from the place the rules are made rather than only behind
settings.

## A rule shown as code

Anything made by tapping is shown as a script in the builder, read-only, with a copy action:
`CatScriptWriter` turns a rule into the same text the reader accepts. The reverse is not always
possible, and it says so instead of guessing - a second group of conditions, an inverted group, a
hash or bin condition, a regular expression, a rebuild of an index group or a time of day is
answered with the reason in words rather than with a script that would read back as a different
rule. A wrong script is worse than no script, because it looks like the rule he made. The round
trip is tested: what the writer says, read back by the reader, is the same rule.

## A .cat file opens as a rule, and how that is declared

The manifest declares the ending by name as well as a type of its own
(`application/x-catfe-rule`), and it declares three kinds of intent: a view of a path ending in
`.cat` with no type constraint (declaring a type there would narrow the filter to it, and the
ending is the only clue most file managers give), a view of our own type, and share targets for
our type and for a name ending in `.cat` - sharing is how most apps offer "open with" on Android
now. The activity does not trust the uri's path for the name either: a content uri from a file
manager is usually an opaque id, so the name is read from the provider with the display-name
column, and the file is never read as a note.

## A .cat file opens as a rule

A `.cat` file tapped in another app arrives as a view intent, and the manifest declares the
ending by name as well as a type, because a file manager usually hands over
`application/octet-stream` with the name as the only clue. The activity reads it and leaves it in
`PendingScript`; the automations screen takes it, opens the script tab and puts the text in the
field with its errors showing. That is what "opens as a rule" means here: no import dialog, no
question about what to do with the file - the file is the rule, and saving it leaves it switched
off and waiting for a dry run. A `.cat` file is never treated as a note, whatever type its
provider claims.

## The three ways in

The automations screen is three tabs rather than one column: the rules he has, the templates to
start from, and the script editor. The three are the same thing underneath - one stored rule, one
matcher, one planner, one approval - and the tabs exist so that the three ways of writing a rule
sit apart instead of piling up. The pause switch and the rules list are on the first tab, the
built-in and saved templates with the repository are on the second, and a script is written and
read on the third; saving a script drops him back on the rules tab with the new rule there,
switched off and waiting for a dry run.

## A rule's mark

Every rule can carry a colour and an icon, from a fixed set of eight of each (`RuleMarks` in
`core:automation`), so a list of rules is read by eye and the same mark shows in the list, the
builder and later in a notification. The colour is a plain ARGB value and the icon is a name;
both are null until he chooses, and a rule with no mark draws an empty circle rather than a hole.
Neither changes anything about what a rule does, which is why they are allowed to be missing.

## Test data

The builder's "Test data" button runs the rule over a fake folder instead of his own, so a rule
can be tried without pointing it at anything of his. The set is built to answer honestly rather
than to flatter the rule: files that match, files that miss an age or size boundary by a day or a
byte, two copies of one content and a third that differs by a byte, a series for a group by name,
two files that want the same name after a rename, a file that is not the usual type, a folder,
and an empty folder. It goes through the same matcher, grouping and planner as a real preview, so
what he learns from the fake set is true of the real one.

## Grouping

A rule can be about sets rather than single files. `group by hash` with `except oldest 1` is the
duplicate finder, and `group by name_before("-")` with `except newest 1` keeps the newest of a
series of APKs. It is a planning concern, not a condition: the conditions decide what the rule is
about and the group decides how many of each thing it touches. A file that cannot be grouped - no
hash, or no separator in its name - is kept, because the rule cannot show it is one of a set, and
a set no bigger than what is kept is left alone. What a group sets aside is listed with its
reason rather than only counted: a plan that quietly drops files is a plan nobody can approve
honestly. The preview groups the same way the plan does, so it can never say five while the run
acts on two.

## The live count

The builder shows how many files the rule catches right now, and keeps it up to date while he
edits. It is the same walk and the same matcher a run uses (`previewRule`), so the number cannot
disagree with what pressing run would do, and it is debounced by half a second so typing does not
start a scan per keystroke. While the rule does not make sense yet the line is not shown at all,
and when the scan could not read a folder or hit the limit of what a rule reads, the line says so
instead of giving a number it cannot stand behind: a confident zero from a folder nobody could
read is exactly the kind of wrong number a person acts on.

## Deleting

No rule deletes a file any more, not even one that says delete. A rule that wants a file gone
puts it in the delete queue, and the file stays exactly where it is until he decides.

The queue is `DeleteQueue.withPlan` in `core:automation`, and it holds one entry per file with
the rule's name and the condition that caught it, because a list of files with no reasons is a
list he approves blindly. He answers with three buttons rather than two: approve, reject, and
"not sure", which leaves the file alone and keeps asking. A rejection is remembered in the
store, keyed by the rule and the file, so the next run does not propose it again; a queue that
keeps asking about the thing he refused is one he stops opening.

The queue is shown inside the bin, above the files the bin already holds
(`DeleteQueueSection` in the app module, filled by `DeleteQueueHost` and handed to the bin through
`BrowserScreen`'s `binQueue` slot). Each row says the file, the rule and the condition that
matched, with a checkbox and three answers. Approving does what the bin does with any delete: the
file is copied into the bin first and removed only once the bin has it, and an approval that
fails leaves both the file and the entry alone. Rejecting and "not sure" only change the entry.

When anything is waiting, the browser says so once as it opens, with a way straight to the
bin, because a queue nobody is told about is a queue nobody answers. The delete action is called
"Put in the delete queue" now, and the warning under it says the same thing: it deletes nothing.

The runner reaches the queue through `DeleteQueueSink`, and a run without one refuses the
delete rather than deleting: a caller that forgot to wire a queue cannot lose a file. A queued
file is not a change - it is counted as waiting, it writes no history entry, and there is
nothing to undo because nothing happened. The words are `RunOutcome.WaitingForApproval` and
`RefusalReason.DeleteNeedsApproval`, so a run's record says in the phone's language what it is
waiting for. `DeleteQueueStore` keeps the queue and the refusals in the app's preferences, the
same whole-file way the rules are kept.

## Adding a capability

Everything a rule can be made of is listed in one place, `AutomationCapabilities`: the four
triggers, the seven conditions and the actions from the one open list. Its ids are the ones
a stored rule and a template file use, so it is the same vocabulary everywhere. A test walks
the sealed trigger and condition types with an exhaustive `when`, which means a new trigger
or condition stops that test compiling until the list knows about it, and a template can say
`requires: ["hash"]` and be refused by name on a build that does not have it.

Adding one is therefore: the type or the action spec, its place in the store's encode and
decode, its place in `AutomationCapabilities`, the builder's field list, and a test. The rule
schema version goes up only when an existing rule would be read differently.

## Network

The app declares `android.permission.INTERNET` and `android.permission.ACCESS_NETWORK_STATE`.
Nothing in the app connects on its own: every connection below begins with something he
presses, and none of them runs at launch, on a schedule, or from a background worker.

Every path that can open a connection, read out of the code:

1. **A saved SFTP server.** Opening a saved connection dials its host and port with the SSH
   client in `app/src/main/kotlin/com/engemaa/fileflow/app/sftp/SftpStorageProvider.kt`. The
   same provider is used by "Copy to a server" and "Save to a server" when he sends files to
   it. Every wait has an end: the dial and the sign-in are given a limit, and so is each
   request afterwards (reading a folder, asking about one file). A server that accepts the
   sign-in and then stops answering drops the session and the screen says so, rather than
   leaving a folder that looks empty or a spinner that never stops. A connection opens on the
   account's home, which the server itself names (the SFTP realpath of "."), and the app's own
   "/" means that home: the top of a server is where its files are, and going up stops there.
   A server that will not say where the home is gets the plain root, and the screen says so
   instead of leaving it unexplained. The folder a server is saved to open is a path as the
   server writes it, so it is translated to the app's own id before it is used: a path under
   the home becomes the id of that folder, a path written without a leading slash is read from
   the home, and a path above the home is refused with its own sentence, because up from the
   top of the home stays there. Reading one as the other put the home in front of an absolute
   path, which is a folder that does not exist, and the browser then fell back to the top
   without saying why. A server has a
   What went wrong is named rather than generalised: a refused sign-in, a key that is not the
   one saved, a server that never answered, a connection that dropped, a request that ran out
   of time and a folder that is no longer there each get their own sentence, in English,
   Arabic and German, worded by the screen from the kind of failure the data layer hands back.
   A failure with no better name still shows what the provider said.
   A server has a way out, at the bottom of its files: back to internal storage, and a Disconnect of its own
   that cuts the connection and lands on the list of servers. Settings is reachable from a
   server's side sheet too, which it was not before. Started by: tapping the server, or
   choosing it as a destination.
2. **The SFTP editor's address check.** "Check the address" opens one TCP connection to the
   host and port he typed and reads the server's SSH banner, in `checkServer` in
   `app/src/main/kotlin/com/engemaa/fileflow/app/SftpSection.kt`. Started by: pressing that
   button.
3. **The SFTP editor's login test.** "Test" signs in to the host and port he typed with the
   user and password or key he typed, and lists the top folder, in `testLogin` in the same
   file. Started by: pressing that button.
4. **A templates repository.** Looking at a repository sends one HTTP GET to the address he
   typed, and one more for each template he opens, in
   `app/src/main/kotlin/com/engemaa/fileflow/app/TemplateRepositoryClient.kt`. The request
   carries an `Accept` header and `User-Agent: Catfe` and nothing else, and the reply is
   capped at 512 KB. Started by: pressing "Look" or opening one template in the automations
   templates dialog.

That is the whole list. There is no analytics, no crash reporting, no advertising, no update
check and no image loading from the network. The automation rules run by WorkManager are all
local file actions (bin, delete, rename, copy, move, tag, favourites, collections, compress,
extract, notify, report, reindex); none of them reaches the network.
`ACCESS_NETWORK_STATE` is only used to ask the phone whether it is online, which is a read of
a system setting and not a connection. A test reads both permissions back from the merged
manifest, because a missing one fails at the moment a server is dialled rather than at build
time.

A saved SFTP connection keeps its host, port, user and name as ordinary settings.
The password is kept apart, sealed with AES-GCM under a key that is generated on
the device and lives in the Android Keystore, where it cannot be read out: not by
the app, not by a backup, not by anyone with the phone's files. Only the ciphertext
and its IV are written down.

- Deleting a connection deletes its ciphertext. Deleting the last one also deletes
  the key, so nothing sealed survives with nothing left to open it. There is also a
  "forget everything" that does both at once.
- The password is never written to a log, never put in an exception message, never
  in an Intent, never on the clipboard, and never returned by the list of
  connections; a connection prints as its name and `user@host:port` and nothing
  else. A connection screen is marked so the system refuses screenshots of it.
- What this does not cover: on a rooted phone that is unlocked, code running as
  this app can ask the Keystore to decrypt, because the app itself does. The
  protection is for the password at rest, not against the phone's own owner.

A private key is kept the same way, as a second sealed entry for that connection, and
a passphrase-protected key keeps its passphrase as a third. A connection signs in with
one method at a time, password or key, chosen on its own screen, so a refusal has one
cause instead of two.

The key itself is read only through the system file picker: the app never browses the
device for one, and once a key is picked the screen says what the file itself claims
about a passphrase, whether that is "it is encrypted", "it does not say", or "it has
none". The file's own header is checked at import, so a file that is not an
OpenSSH private key is refused before anything is saved, and a key this app cannot read
says so. Whether the key actually opens is proved when a connection uses it, not at
import. An encrypted PEM key says it needs a passphrase; the OpenSSH format keeps the
cipher inside the block, so the app says it does not know and takes a passphrase if one
is typed. A wrong passphrase is reported as the key not being readable, not as a wrong
password.

## Themes: one Save, Old and New said plainly, a screen per part

- One Save. Each part of the theme has the Save that keeps the draft, and the list of parts
  no longer carries a second one: two Saves in the same place was the thing he asked to be rid
  of. Leaving the list with changes still asks, and Back is the way out.
- Old and New, said first. The part's screen now says which version is on screen in one line
  before the buttons, and the buttons are Old and New rather than two sentences. Holding one
  compares in place; a tap opens it on its own screen.
- A screen per part, showing that part's own colours. Before this, six of the eight parts
  showed the same sample list, so the preview answered a question he had not asked. Now the
  letters part shows the typeface, weight and text colour; folders shows the folder colour and
  the tools surface; history shows rows in the colours he gave each kind of change; frame shows
  the band above and below the list; background shows the picture's colour with a panel at the
  see-through he chose; the file menu and Settings keep their own samples; the mode part shows
  the list in the accent.
- Saved themes are a screen of their own. The editor lists one row for them, saying how many he
  has, and opening it shows each theme by name with the bin beside it and a way to add the
  draft as a new one. Back returns to the editor with the draft untouched.

## SFTP transport

An SFTP server is read through the same storage contract as the phone's own
folders, so a remote folder can be listed and its files read with the code the
browser already uses. Apache MINA SSHD does the transport, and the connection is
opened once and kept for the session.

What a server says when something is wrong is translated into plain words before it
reaches the screen: a missing file, a refused password, a name already taken, a
server that cannot be reached. The password is never part of any of those messages.

The host key is checked before the password is used: the first connection to a
server accepts its key and remembers the fingerprint against that connection, the
same key is accepted afterwards, and a different key stops the connection with a
message saying what changed and why it is not being trusted. A key that changed is
never accepted automatically.

A folder is read in batches and shown as it arrives, on the device as well as on a
server. The first two hundred entries appear while the rest of the directory is still
being described, with a thin line above the list saying how many are shown so far,
instead of an empty screen until the last entry. The device's own folders used to be read
in one call, which is why a long one looked broken on the phone; they are handed over two
hundred at a time now. The spinner only appears for a folder that has nothing to show yet,
and it says "Reading this folder" rather than spinning silently.
The count of subfolders under each folder name is also bounded: it costs one listing per
folder, which on a server is one round trip each, so only the first thirty folders in a
view are counted rather than hundreds.

The last reading of each folder is kept, so a folder opens with what it held last time
instead of an empty screen while a server answers. Anything shown from that snapshot
carries a line above the list saying when it was read ("Showing what was read 12 minutes
ago. Reading the folder again.") and a "Read again" button; a fresh reading replaces it,
and if the folder cannot be read again the snapshot stays with the line saying so rather
than the list being emptied. The snapshots are capped at thirty folders and two thousand
entries each, because this is a memory of what was seen, not a copy of the folder, and a
folder that could not be read at all is never written down as empty.

The SSH library is given a home directory before it is loaded. It reads the JVM's
`user.home` while its own classes are being set up - the default keys folder, the client
configuration at `~/.ssh/config`, the known-hosts file all hang off it - and Android has no
such property, so the first class that touches it threw "No user home" in a static
initializer and took the screen with it, once, for the whole process. The application now
points `user.home` and `java.io.tmpdir` at the app's own files and cache folders before
anything from the library is loaded, and every SSH call checks that happened: a process that
was never prepared says so in a sentence instead of dying. Everything else in the library
that resolves a home directory resolves it through that one property, so one setting covers
the keys folder, the client configuration and known_hosts alike.

Nothing that talks to a server runs on the thread drawing the screen. Every call into
the transport moves to a background dispatcher, a file carried between the phone and a
server is streamed on one, and so are packing and unpacking an archive, which read and
write streams like any other file work. That was a real fault in an earlier build: the
transport ran on whatever thread called it, which for a folder being opened is the main
one, and archives were packed on that thread too.

Every wait has an end, because a spinner that never stops tells nobody anything. Opening
a connection is allowed twelve seconds, the password or key exchange twenty, and a request
that goes quiet for a stall limit is treated as a server that stopped answering. That limit
is a stall, not a total budget: a folder with tens of thousands of entries, or a tree being
deleted entry by entry, takes as long as it takes and counts each entry as progress. A
quiet session is asked every thirty seconds whether it is still there, and three heartbeats
in a row with no answer is what ends it; the idle backstop behind that is ten minutes,
because a short one is a disconnect that kills a transfer whose other end paused. A
connection that never opened for a reason that might pass - a refused line, a reset, a wait
that ran out - is tried once more after a short pause. A refused password, a refused key, a
changed host key, a name that does not resolve and a server with no encryption method in
common are answers, and are never tried again, so a retry can never become a second failed
login. When the phone itself has no network, opening a
server says that plainly, with the server named and the promise that nothing was sent and
nothing changed, instead of waiting on a connection that cannot happen.

Three things that happen on a real server are handled rather than left to chance.
A connection that drops mid-work is recognised as the connection failing and not as
the server refusing something: the session is thrown away so the next attempt opens a
fresh one instead of reusing a dead channel, and the message says the connection
dropped and that trying once more reopens it. A file deleted after the listing showed
it is reported as gone, and any operation that fails or is skipped reloads the folder,
so a row for a file that no longer exists does not sit there as if it were real. A
refused permission is said plainly, separately from a refused password.

A server can be written to as well as read: new folder, rename, delete and a file
written through the same contract the phone's folders use, so the browser's own
operations and their clash handling work on a server unchanged. A folder deleted on
a server is emptied first, because SFTP removes only empty folders and a half-deleted
tree would be worse than a refusal. The provider declares exactly what it can do, and
the browser's menus follow that declaration: a place that cannot rename or delete does
not offer those actions in the item sheet or the selection bar, rather than offering
them and refusing afterwards. New folder and new file follow the same rule.

Files also travel between the phone and a server as one action. Inside a server
session the sheet offers "Upload a file from the phone", which picks a file with the
system picker and writes it into the folder being browsed, and two ways to bring a
file back: "Save to Downloads", the default, and "Save to a folder on the phone",
which asks where. Both directions go through the same transfer code as a copy inside
one place: the file is streamed rather than held in memory, a name already taken is
kept and the newcomer gets a new one, and the same per-item report and history line
come out at the end. A folder is not carried between the two yet, and says so instead
of half-copying.

A transfer reports what it is doing while it does it: the busy bar shows the percentage
and the bytes moved for the file being carried, and the same bar's Cancel stops it. A
stop, a dropped connection or a file that arrives short leaves nothing behind: the
half-written file is taken away from the place it was going to, and the report says the
work was stopped rather than showing a file that is only part of what was picked. The
copy is chunked so a stop takes effect between two chunks instead of after the whole
file.

Downloads is written through MediaStore, so it needs no storage permission of its
own, and a file stays hidden until it is finished: the entry is marked pending while
it is written and only becomes visible when the writing closes. If that last step does
not go through, the copy is reported as not kept and the half-written entry is removed,
rather than the screen saying a file arrived that Downloads never took. That route needs
Android 10 or newer; below that the sheet offers the folder picker only, because
writing into Downloads there would mean asking for a storage permission the app
otherwise does not use.

## SFTP: round eight, what the server actually said

A pass over the transport that fixed faults he hit on real servers, kept in one place
because most of them were the same mistake in different clothes: the app was guessing
instead of reading what the server, or the key, or the phone, actually said.

- **Two servers were one place.** A saved connection had one browser identity for all of
  them, so two servers shared the listing snapshot, the favourites, the tags and the open
  tabs, and an operation meant for one could land on the other. A connection is now named
  by its own id (`sftp:<id>`), and the provider carries the connection it was opened for,
  so editing a connection's host, user or way in retires the provider that was opened
  under the old one instead of reusing it under the new name.
- **The host key that changed.** It was reported as "could not be reached" and retried.
  It is now its own kind, is never retried, and the message says the key is not the one
  that was remembered. A wrong password is told apart from a dropped line: a refused
  sign-in is recognised before anything that reads an SSH exception as a broken
  connection, and the server's own SFTP status code decides the rest of the mapping
  before any wording is read.
- **The fingerprint that never matched.** It was computed over the Java encoding of the
  key rather than the SSH wire encoding, so it could never be compared with
  `ssh-keygen -lf`. It is computed over the wire encoding now, and comparing two
  fingerprints ignores the padding and the case of the `SHA256:` prefix but not the case
  of the body.
- **Keys that imported and could not sign in.** A key block is parsed whole before it is
  accepted - matching BEGIN and END, a body that decodes - so a truncated file is refused
  at import instead of failing later as if the passphrase were wrong. PKCS#8 and
  encrypted PKCS#8 are named and read, an OpenSSH key's own cipher decides whether a
  passphrase is required, and an encrypted key can no longer be saved without one.
  Ed25519 comes from the `net.i2p.crypto:eddsa` library below Android 13, which is what
  lets a server that offers only an Ed25519 host key be reached at all.
- **Secrets that moved.** A sealed password or key is bound to the connection it belongs
  to - its id, host, port and user - so a ciphertext left in a slot after the connection
  is pointed elsewhere does not open there. A secret sealed before this is opened the old
  way once and re-sealed bound, so the change costs nobody their saved password. Editing
  the address or the way in says what will be dropped rather than dropping it silently,
  and a switch between password and key removes the other one on save, out loud.
- **The server's own path rules.** A typed path forgives what a person writes: surrounding
  spaces, backslashes as separators, `~` and `~/` for the home. A path that came from the
  server is never passed through that: a file whose name holds a backslash or a leading
  space keeps its name byte for byte. `..` is clamped at the browser's root, so a path can
  never address anything above the home, and the top folder cannot be renamed or deleted
  at all - the provider does not offer it, rather than refusing afterwards.
- **Names, as the server spells them.** A server's names are case-sensitive, so
  `file.txt` beside `File.txt` is a second file and not a clash: the conflict check, the
  rename, and the cleanup after a failed transfer all use the destination's own rule. That
  matters most in the cleanup, which used to be able to take a differently-cased namesake
  with it.
- **What a transfer is allowed to remove.** Cleanup now takes away only what the transfer
  itself put there. A name that was already at the destination is somebody else's file,
  the source is opened before anything at the destination is removed, and a file that
  grew while it was read is not condemned as a short copy. A stop cleans up outside the
  cancellation, so the half-written file still goes.
- **Partial downloads.** A file written into Downloads stays hidden until its writing
  closes cleanly, and a delete that deletes nothing is reported as a file that is gone
  rather than as success - a caller replacing a file has to know the old one really went.
- **Deleting a link.** A symlink to a folder is removed as the link it is, instead of the
  folder it points at being emptied; a broken link is deletable at all, because the entry
  is judged by what the server said about the entry rather than by following it.
- **Networks that are not the internet.** A NAS on the home Wi-Fi is reachable over a
  network Android does not call internet-capable, so any Wi-Fi, cellular, ethernet or VPN
  transport counts as a network now, and whether anything answers is left to the
  connection itself.

## Backups

Android's automatic backup is switched off for this app, and the extraction rules
exclude the files that would matter even if it were on: the saved SFTP connections
and the passwords encrypted beside them, the bin's payloads and the search index.
The reason is the credentials: an encrypted password is only as private as the
keystore key it was encrypted with, and a copy that leaves the device takes the
ciphertext away from that key.

## All files access and Google Play

`MANAGE_EXTERNAL_STORAGE` is a sensitive permission. This repository builds a
sideloaded app for its owner, which is why the permission is used directly.

Publishing on Google Play is different: an app that requests All files access
must declare it in Play Console, explain the core use, and pass review. File
managers are one of the accepted app types for this permission, so a release
is possible with that declaration, but it is a review step, not a formality.
A Play release would also need release signing, a privacy policy and current
target API compliance.

## Screen smoke tests

Compiling and passing unit tests does not prove a screen opens: a scroll inside a
scroll, and a sheet asked to expand before it existed, both compiled cleanly, passed
every test, and closed the app the moment they were opened on a phone. A small set of
tests now renders those screens for real on the JVM, with Robolectric as the Android
runtime and the Compose test rule driving them, and fails if the screen does not come
up.

The theme editor, each of its section editors and the way into it are covered the same
way, which is how the same nested-scroll mistake was caught in the editor before it
reached a phone.

These render tests and the screenshot ones live in the debug variant only
(`app/src/testDebug`), because the activity they host is declared by
`androidx.compose.ui:ui-test-manifest`, a debug-only dependency: on the release variant
that activity does not exist, so the tests would fail there for a reason that has nothing
to do with the app. The release variant still runs every other unit test, and that is what
the continuous integration run checks in both variants.

They are deliberately few and shallow: open the screen, look for one piece of text,
stop. They are not a substitute for using the app. They need the Android runtime, which
is heavy: on the small machine this app is built on the Gradle daemon has been killed
while they ran, so a local run can fail for memory rather than for the code, and the
continuous integration run is the one to trust.

## Continuous integration

`.github/workflows/android.yml` runs on every push:

0. the two Android runtimes the Robolectric tests use are downloaded first, with
   retries, and checked to be whole jars. Robolectric otherwise fetches them from Maven
   Central while the tests run, and that download failed often enough on a hosted runner
   to redden a run for no reason in the code. The versions are pinned in
   `gradle.properties` (`robolectricAndroidAll`), and the tests then run offline against
   exactly those jars: if a version stops matching, the build fails and says so instead of
   fetching something quietly. Two are needed - 34 is what the tests run on, 35 is the
   app's own target, which Robolectric reads the manifest against,
1. unit tests,
2. a debug APK build, which proves the app still assembles,
3. the APK uploaded as the `catfe-debug-apk` artifact on the run page,
4. the release variant's own unit tests, so the variant that gets published is tested and not
   only compiled,
5. a release APK build, uploaded as `Catfe-release-unsigned.apk`. It is unsigned on purpose:
   CI holds no key.

`.github/workflows/simple-edition.yml` runs on every push as well, builds the app with
`extras/` deleted, and uploads its APK as `catfe-debug-apk-simple`. It never touches the release.
It fetches the same two runtime jars the same way, for the same reason: without that step its
tests downloaded them mid-run and the job went red on a throttled host, which is worse than no
check at all, because a real failure then hides inside a red that everybody has learned to ignore.

CI holds no signing key and only reads the repository, so the APK on the run
page is signed with a throwaway key and is not the one to install. The APK on
the `latest` release is built from the same commit on the machine that holds
the key, signed by that key through the Gradle signing config, checked, and
uploaded to the release. The release and its download link stay where they
are; only the APK inside it is replaced.

## Licence

Catfe is released under the **GNU General Public License, version 3**. The full text is in
[LICENSE](LICENSE). It covers everything in this repository except `extras/`, which carries the
RAR reader under the UnRAR licence, which is why that folder is the one the simple edition
deletes. [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md) lists every library the app uses and
the licence it comes under.

## App identity

The application id and the visible app name live in `gradle.properties`
(`fileflow.appId`, `fileflow.appName`). Changing either is a one-line change
in one file. The Kotlin package names are still `com.engemaa.fileflow`, which
is invisible to the device.
