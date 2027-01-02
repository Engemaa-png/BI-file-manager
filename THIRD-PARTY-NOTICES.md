# Third-party notices

Catfe is built on other people's work. This file says what it uses, under what licence, and what
that means if you build or redistribute it.

## Catfe's own licence

Catfe is released under the **GNU General Public License, version 3** (see [LICENSE](LICENSE)).
That covers the app and every module in this repository except the one folder below.

If you redistribute the app, or a build of it, the GPL-3.0 travels with it: the source has to be
available under the same licence, and the notices here stay with it.

### The one exception: `extras/`

The RAR code in `extras/` is under the **UnRAR licence**, which is not compatible with the GPL.
That is the whole reason the folder is separate, and why the simple edition is this repository
with it deleted:

- The GPL-3.0 covers everything except `extras/`.
- `extras/` is under the UnRAR licence, through junrar.
- The two are kept apart so that each licence applies to a folder a reader can point at, rather
  than to one program under two contradictory sets of terms.
- Building the simple edition (deleting `extras/`) produces a build that is GPL-3.0 throughout.

## The one that matters most: RAR

The code that reads RAR lives in `extras/`, not in the app, and it is the reason that folder
exists at all.

- **junrar** (`com.github.junrar:junrar`, version pinned in `gradle/libs.versions.toml`) is
  distributed under the **UnRAR licence**. That licence is not a free-software licence: it
  forbids using the code to re-create the RAR compression algorithm, and it does not allow the
  code to be used in a program that can create a RAR archive. Catfe reads RAR and never writes
  one, which is the condition it stays inside.
- Because of that licence, the RAR code is kept in a folder the simple edition deletes. The
  repository as published is the full edition; a build without `extras/` has no RAR and says so
  in the app when a `.rar` is opened.
- If you redistribute a build of this app, the UnRAR licence travels with it. Read
  `extras/README.md` and the licence text inside the junrar artifact before you publish anything.

## Android and Kotlin

- **AndroidX** libraries (Compose, Lifecycle, Activity, Room-free SQLite helpers), the **Android
  Gradle Plugin**, **Kotlin** and **Kotlin coroutines** are under the **Apache License 2.0**.
- **Material 3** components and the Material icon set come with AndroidX Compose Material 3,
  also Apache 2.0.

## Archives

- **Apache Commons Compress** (`org.apache.commons:commons-compress`) reads and writes 7z and
  reads tar. **Apache License 2.0**.
- The ZIP support is the JDK's own `java.util.zip`, which is part of the Android runtime.

## SSH and SFTP

- **Apache MINA SSHD** (`org.apache.sshd:sshd-core`, `sshd-sftp`) is under the **Apache License
  2.0**. It is used for the SFTP client only.

## Templates from a repository

- Reading a templates repository uses the JDK's HTTP client and a small JSON reader; no
  third-party HTTP or JSON library is bundled for it.

## Tests only

These are used by the test suite and are not part of the APK:

- **JUnit 4** (Eclipse Public License 1.0).
- **Robolectric** (MIT), which provides the Android runtime the render tests run on.
- **AndroidX Compose UI Test** (Apache 2.0), which drives those tests.

## What is not here

No analytics, no crash reporting, no advertising, no update checker and no image loading from
the network. There is no third-party code that phones home, and the app declares no permission
it does not use (see "Network" in the README for every path that can open a connection).

If you think something is missing from this list, open an issue rather than assuming it is
deliberate.
