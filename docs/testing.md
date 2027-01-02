# Trying Catfe

For someone who has never used the app. It goes in order: install it, get past the first screen,
then try one thing at a time. Each step says what you should see and what would count as a bug.

You need an Android phone running Android 8.0 or newer, and about ten minutes. Nothing here
needs an account, a server or a network connection except the one SFTP step, which you can skip.

## 1. Install it

Install the **release build**, not the APK on a CI run page:

https://github.com/Engemaa-png/BI-file-manager/releases/download/latest/Catfe.apk

Why this one: the APK attached to a CI run is signed with a throwaway key and is there only to
prove the app assembles. The release is signed with the app's own key, so a later version
installs over it instead of asking you to uninstall.

The package is `com.filemanager.catfe`. If you also install a debug build, it is
`com.filemanager.catfe.debug` and the two are separate apps that share nothing: separate
settings, separate history, separate bin.

Android will warn that the app comes from an unknown source. Allow it for the app you are using
to open the file (usually your browser or a file manager).

What should happen: the app installs, and a cat-over-folder icon appears in your launcher.

What would be wrong: "App not installed", which usually means an older build signed with a
different key is already there. Uninstall that one first.

## 2. First launch

Open Catfe. It asks for **All files access**, and offers a single-folder mode instead.

- Tap through to the system settings screen and grant All files access. Come back to the app.
- If you would rather not grant it, pick a single folder instead. The app then only sees that
  folder, and it remembers it.

What should happen: the list fills with your storage, with shortcuts to Downloads, Documents,
DCIM, Pictures, Music and Movies at the top. The banner about access disappears once it is
granted and does not come back.

What would be wrong: an empty list with no message, a banner that keeps asking after you granted
access, or the app closing on this screen.

## 3. Look around

1. Switch between list and grid from the row above the list. Close the app and open it again:
   it should come back in the layout you left, in the folder you left.
2. Sort by size, then by date. The choice is remembered.
3. Open a folder, then use the back gesture and the breadcrumb to come back up.
4. Tap the two short lines at the far right of the top row to open the side sheet. It holds
   Favourites, Collections, the bin, Tools, Automations, Settings, and the two-line control for
   the access mode.
5. Long-press a file: the action list rises from the bottom of the screen. Try **Copy path**, and
   **Properties** for the details sheet.

What would be wrong: a row that does not respond, a sheet that opens with nothing in it, or a
screen that closes itself.

## 4. Copy, move, rename, delete, and undo

Work in a folder you do not mind changing, or make one with the New button first.

1. Select a file, copy it, open another folder and paste. What should happen: the file appears,
   and the line at the bottom says what happened.
2. Paste the same file into the same folder again. What should happen: a question about the name
   that is already taken, with the option to compare the two files if they are text.
3. Delete something. What should happen: a question first, then a line saying it went to the bin
   (if the bin is on) or that it left the device (if it is not).
4. Open History from Settings. Find the row, tap Undo. What should happen: the file comes back
   and the row says it was undone. Undo stays possible for five minutes.

What would be wrong: a copy that reports success with no file, an undo that does not put the file
back where it was, or a delete that does not ask.

## 5. Archives: making one

1. Select two or three files. Tap the archive button.
2. The creation screen opens with the answers from Settings already filled in: format, level,
   whether what goes in is wrapped in a folder, exceptions, the split size and the name. Change
   the format to ZIP if it is not.
3. Turn on **"Delete the originals once the archive checks out"** for this test.
4. Create it.

What should happen: the archive appears in the folder, the line at the bottom says it was
created, and the files you packed are gone because the switch was on. The app reads the archive
back and compares it entry by entry before deleting anything.

What would be wrong: the originals deleted while the archive is incomplete, or the switch on and
nothing deleted with no explanation. If the check fails, the app keeps the originals and says
so: that is the correct behaviour, not a bug.

Turn the switch off for the rest of the tests so you keep your files.

## 6. Archives: opening one, and what is inside

1. Tap the archive you just made. What should happen: it opens as a place, with the folders
   inside it, the counts and sizes it adds up to, and its own CRC-32 and SHA-256 buttons.
2. Walk into a folder inside it, then back out with the back gesture. Closing it should return
   you to the folder it is in.
3. Use the search field inside the archive to find one of the names.
4. Tap a text or picture file inside the archive. What should happen: it opens, without the rest
   of the archive being unpacked anywhere.

What would be wrong: a flat list of paths with no folders, a file inside that does not open, or
a checksum that fails on an archive the app just made.

## 7. Archives: extracting, and the switch

1. From the archive's page, choose **Extract**. The extraction screen opens first: the folder
   name, a size limit, what to do about a name that is already taken, and the switch
   **"Delete the archive once everything comes out"**.
2. Leave the switch off, extract, and watch what happens at the bottom: it should say how many
   files came out and where, with an **Open** button. Tap it: you land in that folder.
3. Do it again with the switch on, and with a small size limit so the extraction stops at it.
   What should happen: the extraction stops, the archive is **kept**, and the line says why.

What would be wrong: the archive deleted after a partial extraction, or a switch that does
nothing and says nothing.

## 8. Archives: a split set

A split archive is one archive written as several files. The app writes them and reads them.

1. Select a large file, open the creation screen, and set a split size (100 MB, or 10 MB if your
   file is small).
2. Create it. What should happen: several files appear, named `name.z01`, `name.z02`, and the
   last one `name.zip`. For 7z or tar the parts are `name.7z.001`, `name.tar.001`.
3. Tap the last part (`name.zip`), or any part. What should happen: it opens as the whole
   archive, and the page says it was read from N parts joined together.
4. Now delete one middle part from a file manager and open the set again. What should happen: it
   says which part is missing and reads nothing.

What would be wrong: an error saying the archive is damaged when a part is simply missing, or the
set opening as if it were complete with a part gone.

## 9. Archives: a password, and a RAR

1. Make a ZIP with a password on it, from the creation screen. Open it: the app should say it is
   protected before you try anything. Open a file inside it: it asks for the password once.
2. If you have a RAR file (RAR4), open it. It should list, and Extract should be on its own row
   menu without opening it first.

What would be wrong, and what is a known limit rather than a bug: a **RAR5** (what current
WinRAR writes by default) cannot be opened at all. The app reports it as damaged. That is the
known gap described in the README under "Not built yet", not a fault in your file.

## 10. Opening a file from another app

1. Open your file manager, find a text file, and choose Open with, then Catfe. What should
   happen: Catfe opens the file in its editor.
2. Do the same with a ZIP. What should happen: the archive opens as a place, listed.
3. Do the same with a photo. What should happen: the app says plainly that it cannot show this
   kind of file, and names what it is. It should not fail silently.
4. Go to Settings, then **Opening from other apps**. There is a line for each hand-over saying
   what arrived and what the app did with it.

What would be wrong: the app opening on its ordinary screen and ignoring the file, or an
English sentence in an Arabic app.

## 11. Search and the index

1. Type part of a file name in the search field. What should happen: results from this folder and
   everything under it, each with a line saying why it matched. One tap widens the search to the
   whole storage.
2. Try a filter: `type:image`, or `ext:pdf`.
3. Open Settings, then **Index groups**, and make a group for one folder. Build it. What should
   happen: it walks the folder and reports what it found ("Photos: 3 items (2 new...)").
4. Search again with the group built. Results from the index should be checked against the
   device before they open.

What would be wrong: a search that reports results for files that are not there, a build that
never finishes, or a group that loses its scope after a restart.

## 12. Automations

1. Settings, then Automations. Three tabs: rules, templates, script.
2. Make a rule with the visual builder: a name condition and one action, say "add a tag". Use
   **Show what it would match** first: it lists the files and says why each one matched.
3. Press Run. What should happen: the run appears under "What the rules did", with what it
   matched, what it did and what it refused.
4. Try a rule that says delete. What should happen: nothing is deleted. It goes into a queue you
   answer, and the app tells you the queue is waiting.

What would be wrong: a rule deleting a file on its own, a run with no record, or a rule that
matches files it should not.

## 13. SFTP (optional)

1. Settings, then the SFTP section. Add a server: name, host, port, user, and a password or a
   key.
2. Press **Check the address** first. It reads the server's banner, which proves the host and
   port answer, without signing in.
3. Press **Test** to sign in and list the top folder.
4. Save it, then open it from the side sheet. It browses like a folder, with its own Disconnect.

What would be wrong: a spinner that never stops, a folder that looks empty when the sign-in
failed, or a password that appears anywhere in the interface after it was saved.

## 14. The secret folder

1. In the side sheet, choose **Hide this folder**. Give it a name and a passphrase.
2. What should happen: the folder disappears from the list and appears in Settings under
   **Hidden folders**. Opening it asks for the passphrase.

This is a hiding place, not encryption. The files are moved into the app's own storage, and the
passphrase is kept as a salted hash. Do not treat it as a safe for anything sensitive.

What would be wrong: the folder still visible in the list, or the passphrase accepted when it is
wrong.

## 15. Themes

1. Settings, then Themes. Change the mode, the accent, the text colour, or pick a background
   picture.
2. Each part of the editor shows **Old** and **New** side by side. Nothing changes in the app
   until you press Save.
3. Save, then leave the editor with an unsaved change on purpose: it should ask before dropping
   it.

What would be wrong: a colour reaching the app before Save, or text you cannot read after a
change (the editor checks contrast, so a pale pick should be nudged, not accepted as unreadable).

## 16. Reporting a problem

If something is wrong, these make it fixable:

- What you did, in order, in your own words, and what happened instead.
- The build: Settings shows the version at the bottom. Say the whole thing, including the number
  after the dash if there is one.
- A screenshot if it is visual.
- If the app closed by itself: open it again. It shows the trace from the last stop on the next
  launch, with a Copy button. Paste that in.
- If it is about a file opened from another app: Settings, then "Opening from other apps", and
  copy the line for that file.
- If it is about an archive: say which format it was made with and, if you know, whether it is a
  RAR4 or a RAR5.

Do not send passwords, private keys or anything from the secret folder.
