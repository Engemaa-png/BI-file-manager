# Changelog

Every published release, newest first. The `versionCode` is the number Android compares: it
rises by one with every commit, so the releases below skip over the debug builds between them.
The round-by-round detail behind each entry is in [docs/rounds.md](docs/rounds.md).

## 0.3.0 - 2027-01-02 (versionCode 667)

The first release since 0.2.0, and the same app as debug build 0.2.222.

- Delete after a success is a switch set before the work, on the creation screen and on the
  extraction screen, and the question that used to come afterwards is gone. It only acts on a
  proved result: the originals go when the new archive reads back holding every entry, the
  archive goes when every entry came out whole, and a failed check, a partial extraction or one
  stopped at the size limit deletes nothing and says why.
- After an extraction the screen says where the files went, with a button that opens that folder.
- Extract is on a file's own menu for every archive the app opens: zip, 7z, tar, rar and any
  part of a split set. It used to be there only for zip and 7z, so a rar could only be reached
  through the preview. The label is "Extract", not "Extract here".
- A split archive opens from any part, joins its parts as it reads them, and names a part that
  is missing. A part handed over alone by another app says so.
- A RAR, a tar and a set of parts are listed like any other archive; a file inside a RAR or
  inside a password-protected archive opens.
- A .rar or .tar opened from another app is read through the right reader instead of being
  treated as a ZIP.
- The failure lines in the preview and on the incoming page are in English, Arabic and German,
  and an archive that fails to open says why on the page instead of looking empty.
- A rule that unpacks an archive runs under the app's archive limits, and an archive refused for
  being a bomb or too large is refused with its own sentence.
- Opening a file from another app no longer reads its first bytes on the main thread.

## 0.2.0

The release before this changelog existed. It was the first release build: browsing with list
and grid, the core file operations with undo and the bin, ZIP and 7z archives with creation and
extraction, search, the theme editor, three languages, and the app's own signing key.
