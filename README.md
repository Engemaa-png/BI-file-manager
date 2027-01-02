# Catfe

An Android file manager. Kotlin, Jetpack Compose, Material 3.

Catfe browses your storage, moves and organises files, and handles ZIP and 7z
archives. There is no account and no service behind it, and nothing about your
files leaves the phone on its own. The app does hold the network permission,
because two features you start yourself need it: dialling an SFTP server you
saved, and reading a templates repository you point it at. What that permission
is used for, and every place a connection can open, is listed under "Network"
below.

This is an early build. Everything under "What works today" is implemented;
everything else is listed as not built yet.

## The code

The project is eleven Gradle modules in three rings - `core` for rules with no Android in
them, `feature:browser` for the browser screen, `app` for everything that touches the device.
Three files in `docs` describe it:

- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) - the modules, which way dependencies point,
  and where a new thing belongs.
- [docs/architecture/how-a-screen-works.md](docs/architecture/how-a-screen-works.md) - one tap
  followed from the screen to the view model and back, and the ports that keep Android out of
  the screen.
- [docs/architecture/folders.md](docs/architecture/folders.md) - what each folder holds, file
  by file, and where a new file goes.

## What works today

**The screen**

- The app owns the whole window: its background reaches the status bar and the navigation bar
  on every Android version, and every screen keeps its own content inside them, so the clock
  never sits on a title and no button is under the navigation bar. The browser, the access
  screens and Settings each do this through the same inset rule, so a new screen that follows
  the pattern is covered by it.
- The status bar icons are light or dark to suit whatever is behind them: the app's
  background colour, a custom Settings surface while Settings is open, or the top of a
  background picture averaged with its scrim. A dark surface gets light icons even when the
  phone is in light mode.

**Access**

- **All files access.** With Android's All files access permission, Catfe
  browses internal storage and a mounted SD card directly, the way a file
  manager on a computer does. Shortcuts to Downloads, Documents, DCIM,
  Pictures, Music and Movies appear at the top of the list.
- **Folder access.** If All files access is refused, Catfe still works inside
  a single folder you pick in the system picker. The app can only see that
  folder, and it remembers it across restarts.
- If Android takes a saved folder's permission away, the app says which folder
  is out of reach and offers to pick it again, use all files access instead, or
  forget it. It does not show a permission error from inside a listing, and it
  says plainly that nothing was deleted.
- An empty folder, and a folder that cannot be opened, keep their buttons on the
  screen: the message scrolls when it is taller than the space, the way out of a
  failed folder included, and the buttons wrap instead of running off a narrow
  screen.
- No access banner to live with. Once All files access is granted the screen
  stops mentioning it. If it is refused, Catfe makes one offer that you can
  dismiss, and then it stops asking.
- Both access screens scroll. They carry several paragraphs and the buttons that
  grant or restore access, so at a large text size on a short screen the content
  scrolls instead of pushing the one button that matters past the bottom edge.
- Switching between the two modes is in the side sheet behind the two-line
  control, next to Settings: there when you want it, out of the way when you do
  not.

**Browsing**

- List and grid layouts. Whichever you used last is what opens next time.
- A folder opened inside a collection stays inside the collection: the way out at the bottom
  of the screen still leads back to the folder the collection was opened from, which it used
  to forget the moment a folder was opened.
- A collection is a place of its own, so while the list is showing one there is a button at
  the bottom of the screen, "Internal storage" with a back arrow, that takes him out of it and
  back to where he was. It sits beside the New button rather than under it, and the side sheet
  keeps its own row for the same thing.
- Finding a file by its fingerprint looks around first: the search goes through the folder
  he is standing in and everything under it, and only when nothing matches does it ask
  whether to search the whole device. Hashing is slow, so the wide search is his choice
  rather than something the app decides for him, and the line above the results says which
  of the two answered. Both lengths still match, because what he pasted may be a SHA-1.
- Each tool opens as a page of its own from the button on its row in the tools sheet, where
  there is room to work: SHA-256 lists the files in the folder, fingerprints the one he picks
  and copies the result; Empty folders looks at the folders directly inside the one he is in
  or at everything under it, lists each empty folder with its path, goes to it, and deletes
  only the ones he ticks; each row says where the folder is, as a path from the folder he
  started at, because a folder's own id is a document id for a folder picked through the
  system picker and that is not something to read; Largest files takes the size he types as a number with KB, MB or GB beside it - not in bytes, because not everyone deals in bytes - says underneath what size that means, and offers three shortcuts;
  Space gets the map at full height with the list under it. The sheet still runs every tool
  where it is, as before.
- The backup is a zip now, and it carries the pictures chosen for icons: the json entry is the
  same file it always was, each picture sits in a `.catfe` folder inside the zip, and the json
  names the entry each icon belongs to. Bringing a backup back writes the pictures into the
  app's own folder again and points the icons at their new copies, because a path on one phone
  is not a path on the next. A plain json backup from an older build is still read.
- If the app stops before it can show anything, it writes the trace to its own storage and
  shows it on the next launch, in the phone's language rather than the app's (a crash may be
  the language's fault, and the screen that explains it must not repeat the same choice), with
  a Copy button and a way to carry on. The entry says what the app was when it stopped - the
  build, the Android version, the maker and model of the phone, and the language it was
  carrying (what it was set to, whether it was still proving it, and what the phone kept) -
  because a stack trace on its own does not say which of those mattered. The newest three are
  kept. A crash that happens before
  a screen is otherwise impossible to describe, and guessing at one twice is worse than
  reading it once.
- History is a page of its own, not a dialog: each operation with what it touched, when it
  happened and whether it can still be undone, with Undo beside the ones that can. It carries
  its own two choices, whether new operations are recorded at all and how far back the list
  remembers (50, 100, 250 or 500, oldest dropped first). It can be read one kind at a time:
  All, or whichever of new, renamed, copied, moved, compressed and deleted the record actually
  holds, so the chips never offer a kind with nothing behind it. Each row names its kind in
  the language that is on rather than with the name the code gives it.
- The record holds facts, not sentences: the kind, how many, the names it touched and the name
  of the folder it went to. The page writes the line from those facts in the language that is
  on, so an Arabic history reads in Arabic, and the line above Undo says what undo will do in
  that language too. Storing a finished sentence is what made every row English. A row recorded
  before that change still carries its own sentence, and the page shows it rather than showing
  nothing: an old row with no line at all reads as broken.
- The access screen and the screen that says a folder's permission was taken away are
  written from resources like the rest of the app, in all three languages. They used to be
  English sentences written into the screen itself, which is why the first thing a new
  person sees stayed English whatever language the app was set to.
- What went wrong is said in the language that is on. The core still names the kind of
  failure - not found, permission refused, sign-in refused, no answer, connection dropped,
  the server's key changed - and the app turns that kind into a sentence, so an Arabic app
  says an Arabic sentence. The server's key warning carries the two fingerprints as data
  rather than inside a finished English sentence, which keeps them exact in every language.
  Before this, every failure went through one English `when` in the core, so a refused
  password read as English whatever language was chosen.
- The server screens say the same thing in the language that is on. "Test the login" keeps
  the kind the server answered with rather than the sentence an English table wrote for it,
  so the row under a server that refused reads in Arabic or German. The copy-to-server picker
  says which servers he has and where the files land in his language too, and the unused
  English refusal text that only the key-change warning used to need is gone: the warning is
  now written from the two fingerprints where it is shown.
- The automations sheet says everything in the language that is on: its heading, what starts
  a rule, the empty state, the two buttons, and the line under each rule. That line used to be
  built as an English sentence in the sheet ("Ran 5 minutes ago: 3 changes"); it is the facts
  now - how long ago, how many changed, how many were refused - and the sheet words them with
  the language's own plural forms, so an Arabic sheet says دقيقتين after two and does not say
  "3 changes" in English. The notification channel's name and description come from the same
  resources, so the Android settings page for the app is not English either.
- Bringing rules in and taking them out says what happened in the language that is on. The
  import no longer builds its line as English text: the transfer reports why a file or one rule
  in it was refused (not a rule file, made by a newer build, no rules in it, a numbered rule
  unreadable, a named rule from a newer build) and the settings screen writes the sentence, so
  the line and the reasons after it read in Arabic or German. The export line, the hash
  problem, the template messages and the delete warning come from resources as well, and the
  counts use the language's own plural forms.
- The runs screen says what happened to every file in the language that is on. The run record
  used to keep the finished sentence ("moved to /Download", "the copy has no usable
  destination"), which said English in every language and said the language of the build that
  wrote it rather than the one the phone is in now. It keeps the facts instead - what was done,
  and the name or the count it was done with - and the screen writes the line when it reads it,
  including the forty-two reasons a run can refuse one file. A record written by an older build
  is read back as it was written and shown as that build's words, because guessing what they
  meant would be worse. The report file a run writes, the notification it raises, and the text
  the share sheet carries all use the same words, so nothing about one run is said two ways.
- The totals under the runs are worded by the app too. "3 runs, 12 matched, 10 done, 2 refused
  (83% of actions worked), 1 finished cleanly. About 1.2 s a run. Most often refused because:
  a file with that name is already there" used to be built in the core, which has no language;
  the core counts now and the app says it, in the same words the run rows use, and the report
  a schedule writes is worded the same way so a summary that arrives on its own matches one he
  asked for.
- The templates dialog says why a repository, or one template in it, could not be used, in the
  language that is on: nothing at that address, the repository answered a number, the file is
  too large, it could not be reached, it is not a manifest, it says no format, it is from a newer
  Catfe, it lists nothing, or one template is unreadable, incomplete, points outside the
  repository, names no rule shape, is from a newer Catfe, uses an older shape, or needs a
  capability this build lacks. The client reports the reason and the dialog words it; the
  category line under each template ("Storage · version 3 · templates/old-apks.json") comes from
  resources too, with "Other" said in the language rather than left in the manifest's English.
  The messages still carried inside a storage exception (Downloads, a picked file) are not on
  any screen: the browser words the kind, and the message is only a log line.
- The dialogs say everything in the language that is on: the conflict dialog for two files with
  one name, the archive-type chooser, the batch rename (with the count in the language's plural
  forms), the tools sheet, the bin's first-time explanation, and the banner that asks for all
  files access. What is left in English on a screen is the line the browser shows when something
  finishes, which is the next piece.
  The first half of that is in: the lines the browser shows about hidden folders and
  passphrases, tabs, creating and renaming, the bin, collections, archives, comparing, find and
  replace, copying to the clipboard, the history switch and the search fingerprint now come from
  resources in the three languages, with counts in each language's own plural forms. The view
  model says which line and with what numbers; the screen writes it.
  The second half is in too, and it is the whole of what the browser says when something
  finishes: what a delete did (into the bin, gone for good, left alone, already gone), what a
  collection took and what it already had, bookmarks and favourites, hidden folders put back,
  extracting and the ZIP that will not open, the five-minute copy kept before a delete, undo and
  redo and every reason either can refuse, the index lines, why a file cannot be compared, what
  a replace changed inside the comparison, finding a file by its fingerprint, compressing, and
  what went on the clipboard. Several of those lines are several sentences joined, or one
  sentence with another inside it, so a language can put the number and the name where its own
  grammar wants them instead of gluing a count onto the front.
  The name of the operation is translated too: the line under the progress bar, the label the
  notification carries while he is in another app, and the sentence a stopped or finished
  operation leaves behind. The label travels as a line to say rather than as a word, and the
  progress line is built in one place by both the screen and the notification.
  The sentences core used to write for itself are gone: an operation reports what kind it was
  and how many items were done, skipped or failed, and an extraction reports how many entries
  came out and how many did not, so the line that sums either of them up is written in the
  language that is on rather than assembled in English where there is no language at all.
  The two lines an archive says when it wants a password, and the line that says an index
  already has that name, are resources too.
  The batch rename is the last of it: why a pattern cannot be read (a brace or a bracket never
  closed, a command that does not exist, a function given the wrong number of values, a quote
  left open, with the place in the pattern where the reading stopped) and why one name could not
  be worked out (a line the file does not have, a word the line does not have, a sum of text, a
  division by zero, a name left empty, a name two files would share) are kinds now, and the
  dialog and the screen word them in the language that is on.
  A batch's per-item failures are kinds now too: a file that is already in the folder, a name
  that is taken, a file that did not arrive, and a storage failure, which the screen already
  names. The words a server or the system itself wrote still travel with the item and are said
  as they came, because those cannot be translated. The dead English sentence that summed a
  transfer for the sheet is gone.
  The journal's word for an operation is read rather than replaced: the rows this app writes
  are mapped to their line in the language that is on, and a row from an older build keeps the
  word that build used, because showing it is better than showing nothing. The history and the
  recovery notice both read it that way.
  The two labels the app hands the browser when it uploads or saves to the phone, the place it
  names when it saves to a picked folder, and the line it says when a place has no folder to put
  something in, come from resources now as well.
  An archive that will not open says why in his language: too many entries, more bytes than the
  app will take out, one entry too large, entries that expand past the size limit, no room to
  open or to build it, an entry that could not be written, a ZIP or a 7z that looks damaged, and
  the password it wants or refuses. The kind is the useful part - "this ZIP is damaged" and
  "there is no room to open it" are different problems - so the archive core reports the kind
  and the number, and the browser writes the sentence.
  Two of those kinds are refusals rather than failures, and they follow the rule he set. An
  archive that holds an entry trying to escape the folder it is being taken into, or one whose
  contents would grow far past what the bytes in it could hold, cancels the whole extraction:
  nothing is written, and the file is named dangerous and untrusted with no way to carry on
  anyway. The escape is caught while the archive is listed, which happens before the writer
  starts, so "nothing was extracted" is true rather than nearly true. The bomb rule waits until
  64 MB has come out before it speaks, so an ordinary file that merely packs well is never
  refused by it, and the plain size and count limits remain the ones that protect the phone.
  A cancel, a refused archive or the app being killed in the middle of an entry used to leave a
  file wearing a name that says it is complete. Every entry is now written under a temporary
  name beside where it belongs and takes its real name only once it is whole, so what an
  interrupted extraction leaves behind is either the finished file or a `.catfe-part` file, and
  never a half one under the right name. An entry that fails takes its temporary copy with it.
  Where the line falls between stopping and warning is written down in one place now, because
  two of his rules meet there. A path that escapes the target, a bomb, and an entry that is a
  link, a pipe or a device are refusals: each can write outside the folder or fill the phone,
  so there is no safe way to carry on. An APK inside the archive is a warning shown with the
  file list, and the extraction continues, because refusing his own archive for holding his
  own build would be the app being wrong about the world.
  An entry's path is resolved the way the file system resolves it rather than by looking for
  ".." in the string: each step up cancels the step before it, and only a path that would
  step above the target is an escape. So "a/../b" is the same file as "b" and is written,
  while "a/../../x" is refused however it is spelled, with backslashes, a leading slash or a
  drive letter in front of it.
  Testing a new archive has three outcomes rather than two. It passed, it failed, or it could
  not run at all, and the originals are offered for deletion only after a pass: a test that did
  not run knows nothing, and knowing nothing is never the same as passing. The same boundary
  holds on the delete queue.
  When an extraction is refused partway, the refusal carries what had already happened, so the
  screen can say "these landed and the rest was never attempted" rather than "nothing was
  extracted". Landed, attempted and failed, and written but could not be verified are three
  separate lists, because they ask three different things of him.
  The archive settings have a page of their own now: what an extraction does when it passes
  the limit he set, and every answer a new archive starts with - format, level, split, folder,
  pictures and videos stored rather than deflated, the name and the exceptions. The password is
  the one thing not kept, and the page says why. The way in is the archive section of general
  settings: the two choices made most often stay on that section, and the button under them opens
  the page, which is the whole screen while it is open and brings the back arrow to the settings
  list. The entry from the archives place is still to come.
  The rules an extraction screen needs are worked out before anything is written: what happens
  to a name that is already in the folder - ask, replace all, skip all, or rename all with the
  pattern the app already has - and how much room the extraction will need. Both are plain
  rules with tests, so the screen only has to show the answer instead of deciding it.
  Compressing now opens a creation screen instead of a one-line type question: the name starts
  as the folder's own name, the format is one of the formats left switched on in the archive
  settings, and the password is a checkbox that opens its field on the same screen. The rest of
  his layout - the level, the split, the exceptions with their + list - is not on it yet,
  deliberately: nothing on this screen is a control that does nothing. Those arrive with the
  code behind them.
  It opens with what the archive settings page holds, so the format and the folder choice he set
  there are what he sees, and changing either on the screen applies to that one archive. A ticked
  password box with nothing typed is refused with a line instead of quietly making a plain
  archive, and Cancel sits beside Create.
  The creation screen now carries the rest of what he drew: the compression level, the
  exceptions with an Add and a chip he can tap to take one out, and the switch that leaves
  pictures and video stored as they are. All of it comes from the archive settings page and all
  of it reaches the creator, so the level is the level that is used and the exceptions really
  keep those names out. The password note says the way to a plain archive is to leave the box
  unticked, which is what the box now does.
  The naming and sizing of a split archive is worked out before anything is written, and the
  two formats split differently on purpose: a split ZIP is numbered volumes ending in .z01 and
  the last one carrying .zip, which is the shape WinRAR and 7-Zip both open, while a split 7z
  is plain byte ranges ending in .7z.001, which 7-Zip and this app read and WinRAR does not read
  at all. A missing part is named rather than reported as a damaged archive.
  If his exceptions leave nothing to pack, creating stops with a line saying so instead of
  writing an empty archive that looks like it worked.
  Taking an archive apart opens a screen of its own first, with the answers he asked for: the
  folder name, which starts as the archive's own name and puts the contents straight into the
  current folder when it is cleared; a size limit, with what happens past it coming from the
  archive settings; and the answers about a name that is already there - replace all, skip all,
  rename all - which the plan applies to every entry before anything is written. Asking per file
  is not offered yet: the core can hold that answer, but the question itself does not exist, and
  an option that quietly did what another one does would be worse than one that is not there.
  When the limit is passed the extraction stops at the end of an entry rather than inside one,
  so nothing is left half written, and if the setting says to ask, it says how many entries
  have come out and offers to carry on with only the entries that never ran.
  A plain .tar is opened by its name, the way an unknown archive is recognised, and it goes
  through the same rules as the other two: a link inside it is refused, because a link is the
  quiet way out of the folder; a name that leaves the folder stops the whole extraction before
  anything is written; and the size limit is judged at the end of an entry here too. tar is the
  one of the three that is not compressed, so what it holds is what it is.
  An old ZIP does not say what its file names are, so the archive settings now carry the
  character set they are read in: UTF-8, which is right for anything modern, and the guesses
  that cover a name written on a machine that predates the flag - Western, Cyrillic on Windows,
  Cyrillic on DOS, and Latin-1, which every phone has. Only the ones this phone can actually
  produce are offered, because a choice that cannot be honoured is worse than one that is not
  there.
  tar is a format the app writes now as well as reads, and it arrives the way the other two
  did: the type, its label in the archive settings, the switch that turns it off in the
  question, and the creation path all in one piece. tar carries no password and no
  compression level of its own, so the screen says that instead of showing controls the
  format cannot honour: a password typed with tar chosen stops with a line rather than
  quietly making a plain archive that looks protected.
  A split archive is written now, not only named. The archive is made once in a folder of its
  own and then handed over part by part under the names its format wants, and the folder goes
  with it, so a failure halfway leaves nothing behind. A ZIP ends its parts between entries,
  because an entry cut in two is unreadable on the other side of the cut; a 7z and a tar are
  cut as plain byte ranges, which is the shape 7-Zip itself writes for them.
  Deleting after a success is a switch he sets before the work, on the creation screen and on
  the extraction screen, and the question that used to come after it is gone. The switch never
  acts on its own: the originals go only when the new archive is read back and holds every entry
  that went into it, and the archive goes only when every entry came out whole. A check that
  failed, a check that could not run, a partial extraction and an extraction stopped at his size
  limit all delete nothing and say why, because a switch that quietly does nothing is worse than
  no switch.
  After an extraction the screen says where the files went and offers to open that folder: he
  lost track of the folder more than once, and the one thing he cannot see from where he stands
  is the place the files landed. Nothing is said after a creation, because he is already
  standing in the folder the archive was written to.
  The Extract action appears on the row's own menu for every archive the app can open - zip,
  7z, tar, rar, and any part of a split set - instead of only zip and 7z, so opening the preview
  first is no longer the way to reach it. The label is "Extract" everywhere, not "Extract here".
  A split archive is read back as the set it is, not as one part. Tapping any part - the last
  volume of a ZIP, or any .7z.001 or .tar.001 - finds its brothers in the same folder, reads them
  in the order they were written and joins them as they are read, so nothing is copied to the
  disk first and a set too big to fit twice costs nothing extra. A part that is missing is named
  before anything is read: a set with a hole in it is a broken archive, and saying which part is
  missing is the only useful answer. A part opened from another app arrives alone, and the page
  says that instead of calling the archive damaged.
  RAR, tar and a set of parts are listed the same way a ZIP is, from the same place: tapping one
  used to be read as an unknown file because the endings .rar, .tar, .z01 and .001 were not on
  the list of archives, and a file inside a RAR or inside a protected archive could not be
  opened because the plain reader knows neither. Both are read through their own extractor into
  a sink that keeps the entry in memory, so opening one file still writes nothing to the disk,
  and a protected archive asks for its password once and keeps it while it is open.
  An archive that fails to open now says why on the page itself. Before, the listing page drew
  nothing for a failure, so a refused or damaged archive looked like an empty one.
  The lines the preview says when it cannot draw something are in all three languages now
  instead of English only, and so are the lines the incoming page says when another app handed
  over a file it cannot read.
  A rule that unpacks an archive runs under the app's archive limits, and an archive that is
  refused - a bomb, or more than the app unpacks at once - is refused with its own sentence
  rather than the raw message of an exception.
  Stopping at the size limit is no longer written into the journal as a job that needs
  recovering: he asked for the stop, the entries that landed are whole, and the entry says it
  stopped instead of sending him looking for damage that is not there.
  RAR is the last format and the only one the app reads without being able to write it. It lives
  in the extras folder rather than in the app, because the library that reads RAR is under the
  UnRAR licence and the simple edition - this repository with `extras/` deleted - cannot carry it.
  The app reaches it the way it reaches the extras list: the class is looked up by name rather
  than imported, so deleting the folder still builds and simply has no RAR, and a build without it
  says RAR extraction is part of the full edition when a .rar is opened instead of calling the
  file damaged. The creation screen never offers RAR at all: the app has no writer for it, and a
  format offered where writing happens and then refused would be the lie this screen has avoided
  everywhere else. The reader answers to the same rules as the rest - a path that would leave the
  folder is refused before anything is written, a link is refused, and the count, the sizes and
  the growth ratio are judged the same way - and a .rar opens as a place like any other, so the
  browsing, the numbers and opening a file inside all work for it.
  Once everything in an archive has come out and landed whole, the archive itself is offered for
  deletion the same way the originals are offered after a creation: how many entries came out of
  it, and it goes to the bin rather than out of reach. A partial extraction offers nothing, since
  the archive it came from is still needed.
  The archive settings now hold two limit questions rather than one, because they are two things.
  What happens when the extraction passes the limit is about everything that has come out added
  together; the new one is about a single file that is bigger than the limit all by itself, which
  could never fit however much room is left - stop, or leave it out and carry on. Someone who
  types 100 MB often means the second.
  An archive opened as a place now says what it is as well as what it holds. The line under its
  name counts the files and folders apart and gives the unpacked size against the archive's own,
  with the ratio as a number he can read; a password-protected archive says so; the warnings that
  do not stop an extraction are listed there, which today means an APK inside. Search narrows the
  list and Name or Size arranges it, and the two readings he asked for are buttons: the CRC-32 of
  the archive's own bytes, and its SHA-256, both read straight through the stream with nothing
  written anywhere.
  A file inside an archive can be opened without unpacking the rest of it: tapping one reads that
  entry out of the archive into memory, up to the same cap a preview already uses, and shows it,
  and closing it goes back to the place he was standing in rather than shutting the archive. A
  file this app cannot show says so and points at extracting it, instead of opening a viewer that
  would fail.
  The originals are offered for deletion once the archive has been checked, and only then: the
  new archive is read back and compared with what went into it, entry by entry, and the question
  is asked only when the two match. It says how many entries were read back and how many files
  would go, and they go to the bin like every other delete rather than straight out of reach. A
  check that failed offers nothing, and one that could not run offers nothing either, because
  knowing nothing is never the same as passing.
  The two places that ask about a name being taken speak one language now. The archive settings
  used to offer Ask me, Rename one of them, Overwrite and Add a number while the extraction
  screen offered Ask me, Replace all, Skip all and Rename all, which is two vocabularies for one
  question. There is one enum and four words in both places: Ask me, Replace, Skip, Keep both.
  His stored answer is carried across rather than reset - Overwrite becomes Replace, Add a number
  becomes Keep both, and Rename one of them becomes Ask me, because it never applied anything by
  itself, it only ever asked.
  Asking about a name that is already there is on the screen again, and it is one question
  rather than a queue of them. The archive is listed and planned first, and every name that would
  land on one already in the folder goes into a single dialog before a byte is written: each name
  starts at keep both, because that is the answer that cannot lose a file, the three buttons
  above the list answer all of them at once and say the count in their own words, and any single
  name can still be changed below. Nothing is written until he answers, so cancelling costs
  nothing. After it runs the line says how many were renamed, replaced and skipped, which is the
  only place he can check that forty clashes went the way he chose.
  The extraction screen now says where the contents go and how big a part may be. Where it goes
  is a folder he picks from a tree that opens where he is standing and walks down one folder at
  a time, with going back up done by the way he came rather than by asking a provider for a
  parent it cannot always name; the line above it says "here" until he picks something. Max size
  gained a Custom answer with a field for the number in MB, and an empty or zero number keeps
  Extract shut rather than quietly meaning no limit at all.
  tar is chosen on the creation screen without the level and the password being offered at all,
  because it has neither: the screen says so in a line where those controls would be, instead of
  showing buttons that would do something other than what they say. Choosing tar clears a
  password that was already typed, so a format that cannot keep one is never handed one.
  The archive settings now carry the two things he asked for. One is what an extraction does
  when it passes the size limit he set for it: stop outright, which is the default, or ask at
  the moment it is reached. The other is the set of answers the creation screen will open
  with, so the same choices are not made again every time: the format, how hard it is packed,
  whether it wraps in a folder, the split size, the exceptions and the name. The password is
  deliberately not among them, because his own rule is that a password is never stored, so
  the box stays empty and the screen will say why.
  The extraction a rule runs stages the same way, so an automation that is cancelled halfway
  leaves `.catfe-part` files and never a half one under a name that says it is whole.
  The storage error kind moved down into the model, so a batch can say what actually stopped an
  item: the server refused the sign-in, the folder is gone, the name is taken, the place did not
  answer. The storage module keeps the old name as an alias, so nothing else had to change.
- The Tags page reads as a list of tag names, each with how many files carry it, and tapping a
  name drops open what is under it: the file's name, where it is and which collection holds it.
  Tapping it again puts it away, so the page stays a list of names rather than every file of
  every tag at once.
- Round seven, first slice. The Tags page and the button above the list that opens it are one
  switch in Settings now, under the sheet's items: he could not take either of them off, and
  they are the same page reached two ways, so one switch covers both. The bottom of Settings
  says which build he is on, name and number, read from the package rather than typed in.
  A copy, a move or an unzip can be stopped from the top of the screen: an × sits in the band
  above the list, and in the selection row too, only while something is running. The line that
  says what is running used to carry its own Cancel button and scroll away with the list; the ×
  does that job now and cannot scroll out of reach.
  The row of tags says the tag names and nothing else, and tapping one drops open what is
  inside it - the names in the place he is looking at, with the count - the way a toggle list
  does. It still narrows the list, and tapping the same tag again puts the list away.
  Building an index no longer blocks the next one, in both places the groups live. The runner
  already kept a queue; the page in Settings was refusing the second request and the sheet was
  refusing it too, so both now leave their buttons open and a group waiting its turn says so.
  Changing or deleting is only held back for the group that is being built, and a new group can
  be made at any time.
  An index built, and an index thrown away, are rows in the history now: the row names the group,
  the filter has a word for each, and the row says plainly that no file moved so there is
  nothing to undo, rather than offering an undo that would do nothing. A build is written down
  where it finishes rather than on the screen that asked for it, so a build started from the
  sheet, from the page, from the app opening, from a folder opening or from the clock all land in
  the history; a delete is written down by whichever page he deleted it from.
- One field for both looking and going. A word in the search field searches; a path goes to a
  folder, read the way a Linux shell reads one: "/" starts at the top of the place, "~" is that
  top said another way, "./" is the folder he is looking at and "../" the one above it. While he
  types a path the field offers folders that start with what he has typed, each with its trail
  under the name, and the keyboard's Go opens the one that is left or the one typed in full. A
  path that leads nowhere says so instead of searching for the words. The separate "Go to a
  folder by path" entry is gone from the side sheet: the field does that now, and a second
  control for the same thing was one too many. The suggestion rows have their own renders, in
  Arabic and in German, one of them with a deep folder so the trail under a long name is seen
  wrapping rather than read about. A path is drawn left to right even on a right-to-left screen,
  because "/DCIM" laid out in an Arabic paragraph puts the slash at the end and that is a
  different path; a search keeps the screen's own direction, since those are his own words.
- Arabic's dual is its own form, and the counts use it: after two, the noun is "عنصرين" and
  "ملفين", not the plural "عنصران" or "ملفان". Every count in the app that has a two form does.
- The bin says everything in the language that is on: its title, what it holds (the count, the
  size and how long things are kept, with the language's own plural forms), what each row says
  about how the item is held - packed and from what size to what size, kept as it was, or a note
  whose file is still on the device at a path - and the two buttons on a row. Those lines were
  sentences built where the bin is kept, which is English whatever language the screen is in;
  the bin now hands over the facts and the screen words them. The preview's empty line, its
  Close button and the folder chooser's labels come from the same place. Each of the three has
  its own render in Arabic and in German. Those three draw in their own window rather than in
  the screen behind them, so the renders capture that window; a render of the screen alone
  comes out as an empty frame, which is how the first attempt at these three looked. The
  chooser's current-folder line is drawn left to right even in Arabic: a path read in the
  screen's direction puts its slash at the end, and that is a different path.
- The collections dialogs and the icon picker say everything in the language that is on: the
  heading, what a collection is, the count of entries in the language's own plural forms
  ("مدخلان" is a dual, not a plural), where a collection creates things, the folder chooser's
  title for a new or an existing collection, and in the icon picker the two headings, the
  line about which icon wins, the picture and default buttons, and the names the drawings
  carry for a screen reader. Each of the two dialogs has its own render in Arabic and in
  German; the collections ones are drawn with the clock moved by hand, because the name
  field's cursor blinks forever and a screen holding one never reports itself settled. The
  Arabic heading for a kind of file isolates the extension, so ".txt" keeps its dot at the
  front: a dot is direction-neutral and would otherwise take the paragraph's direction.
- The search field is the one place a path is typed, and its hint says so in the language that
  is on: "Search in Documents", and the same in Arabic and German. The hint names the place
  and nothing else: at the width the field gets on a phone, with the place named in the
  language on, a second clause runs past the end and is cut mid-word. What the field takes -
  a word or a path - is taught by the suggestion rows as soon as a slash is typed. The hint used to say "~ for this place", which is not what the
  field does with it: "~" is the top of the place, the same as "/". The hint names the place
  the way the breadcrumb above it does, so the top of internal storage is "Internal storage" in
  English and "التخزين الداخلي" in Arabic, not the provider's name in every language. The two
  renders show the open field with its hint, in Arabic and in German.
- A file can be followed from its details sheet. The app remembers its size and the moment it
  was last changed, and checks it once each time a place opens, saying on screen if it changed,
  was moved or is gone. It is a check at open, not a watch in the background: nothing runs
  while the app is closed, and a file on a server is only checked once he is signed in to that
  server. Following and stopping are both in the sheet, with the line above the button saying
  which of the two the app does.
- Language: English, Arabic or German, from Settings, and Arabic turns the whole interface
  right to left. A number and its unit stay together in that direction: "39.1 MB" and "45%"
  read the same way in Arabic as in English, instead of the unit sliding in front of the
  number. The choice is handed to the phone on Android 13 and up, which keeps the app's own
  language and applies it before any of the app's code has run; below that the screens apply
  it themselves. Nothing about a language touches the activity while it is being attached,
  which is the one moment a mistake cannot be caught and the app would never open again. On
  Android 13 and up the phone owns the language once it is set, so the app does not apply it a
  second time on that path - one mechanism, not two - and the choice is written down before
  the phone is told, because applying it can recreate or finish the activity underneath the
  call. The screens' language wrapper also keeps the activity reachable while it swaps in a
  context for the chosen language: a context made for one language is not a wrapper around
  the activity, and anything that walks the context to find one - the system pickers' launchers
  do exactly that - would find nothing. A choice is also proven before it is trusted: it is written down as being applied and
  marked done only after a frame has been drawn in it, so a choice that a launch did not survive is
  dropped on the next start, here and on the phone, and the phone's language is used instead.
  A saved language nothing can resolve reads as "follow the phone" rather than taking the app
  down. Each language is named in itself in the list. The Settings list and the
  language section read from the app's string resources in all three languages, and so does
  the History page, down to the month names in its dates, the day on a file row and on a file tile, and the details sheet (its labels, what kind of file it is, the size, what a folder holds with the counts in the shapes the language asks for, the day, the permissions, and the place it sits in - the phone's own storage is named in the app's language there too), and the file menu with the questions
  it opens (rename, delete, paste, archive password, the two-file comparison), and the browser
  chrome (the search field, the grid and list switches, the selection actions and the side
  sheet), the New button with the empty-folder message and its two ways to fill it, the path above the list and the strip of open folders (the phone's own storage is named by the app, so it is said in the app's language rather than in the provider's English), the tools as full screens, and the Settings sections that describe what the app does
  (the bin, the archive types and their two questions, what a row shows, the icons for a kind
  of file), and the appearance editor with the theme editor around it (the mode, the accent,
  the text colour, the letters, the surface behind the list, the background picture with its
  dimming, the transparency of the panels, and the menu and Settings colours), down to the
  names of the starting colours, which a screen reader speaks on a swatch, and the backup with
  the question that brings one back (what each part holds, what the file holds, and what a
  restore did, counts included), and the index groups page with its sheet and its form (what a
  group covers, how old its build is, when it rebuilds, why a name is refused, and the line a
  rebuild reports), and the SFTP section with the editor, its two questions and the two screens
  that refuse to open a server (the phone is offline, nothing is kept to sign in with), and the
  line above the file list that says how old what is on screen is ("read 12 minutes ago"), which
  a saved server uses too, and the actions an automation can take with their fields, the
  templates it can start from, and every reason the builder gives for refusing to save a rule
  (core/automation keeps the ids and the reasons and none of the sentences, so a missing
  translation cannot fall back to English: the compiler names it), and the automations page
  itself: the rules list with the line under each rule (when it runs, how much it matches,
  what is worth a second look, with the counts in the shapes Arabic asks for), the pause
  switch, the summary on a clock, the templates, and the two questions that delete a rule or
  keep one as a template, and the rule builder: its headings and switches, the eight trigger
  chips with the note under each, the condition editor (the field, the comparison, the unit,
  the size and the date) and the folder picker, and the dialogs it opens: what a rule would
  match (the count, the reason for each file - "the type is \"apk\", it changed more than 7
  days ago" - and the actions it would take), what a run did, and the templates repository;
  the search results (the count line with its counts in the shapes Arabic asks for, the line
  that says where they came from and how old that build is, the kind chips, the two search
  modes and the scope chips, and the word for a result that has gone since the index was
  built); the rest of the screens still say their words in code and are being moved over a
  screen at a time.
- Compare the two files when a name is taken. The paste question marks each file whose name is
  already there and offers "Compare the two files": the two are shown side by side with size,
  date and whether their SHA-256 fingerprints match, and the app says plainly when the contents
  were not compared instead of implying they are the same. From there he can leave the copy
  out, replace the one that is there (it goes to the bin when the bin keeps it), or keep both,
  which gives the copy a number as before.
- Bookmark a single file, not just a folder. A file's menu offers "Bookmark this file" and the
  side sheet lists it with its own icon; opening the bookmark goes to the folder that holds the
  file and marks it there, because a bookmark to one file has to land on the file. Favourites
  written by older builds still read as folders.
- Go to a folder by typing where it is, from the side sheet. With all files access the app
  addresses folders by their real path, so the typed path is the folder it opens; the field
  says what is wrong (not a full path, nothing there, a file rather than a folder) and "~"
  stands for internal storage. Under a single granted folder Android hands out opaque document
  ids, so the offer is not shown there: a typed path could not be honoured.
- An operation that stopped halfway can be finished from the recovery notice. A copy or a
  move keeps the files and the place it was going, so the notice offers "Finish it", which runs
  the same files into the same place and leaves anything that already arrived alone rather than
  copying it twice. A delete keeps nothing: the items are gone, so it is not offered.
- A long operation keeps running when he leaves the app: a copy, a move, a delete or an archive
  still going after four seconds becomes a foreground service with a quiet notification saying
  what is running and how far it has got. Anything shorter shows nothing, so a notification
  only appears when it is worth reading. Notifications are asked for the first time one is
  actually needed, never at launch, and the work carries on whether or not he allows them.
- Show and hide hidden files. A name that starts with a dot is off the list until he asks
  for it, from the side sheet's "Show hidden files"; the choice is remembered, and while it
  is on the count, the selection and the actions all see the same files he does.
- Breadcrumbs, up-one-level navigation, and the system back gesture.
- The app opens where you left it: the folder you were in is remembered for each
  storage root, and the breadcrumbs above it come back with it. A saved position
  is a convenience, never a trap: if that folder has gone, the app opens the root
  and says nothing about it.
- One row of controls above the list, with a round search button at its leading
  end and the rest beside it: sort, list or grid, select, paste when there is
  something to paste, and refresh. Tapping the search button turns that row into
  the search field. Closing the field clears the search. The row is at least one
  button tall but grows with the font, so a large text size makes the search
  field taller instead of cutting the top and bottom off it.
- The way into the side sheet is two short lines at the far right of that row,
  outside the part that scrolls sideways, so it can never scroll out of reach, and
  it stays there while the search field is open, because a search is exactly when
  a jump to another place is wanted.
  The sheet slides in from the edge it sits on over about a fifth of a second and
  slides back out; it does not appear and vanish. On a right-to-left phone that
  edge is the left one, and the slide comes from there too.
- Directly above the list, one slim line for the path you are in. Each step is
  tappable, the folder you are in is marked, and a deep path scrolls sideways
  instead of wrapping onto a second line.
- The list takes the full width and the full height under those two bands,
  nothing wasted around it. The New button floats over the bottom, so the last
  row or tile can always scroll clear of it. A row is two lines of text, so its
  height follows the phone's text size rather than a fixed 64dp that cut the
  second line in half at a large font, and dragging a row to reorder it reads the
  same height, so the row still lands where the finger let go.
- The side sheet: the two-line control opens a sheet over the list, a third of
  the screen wide, on the side the control sits on, and it is opaque so the list
  behind it does not read through the names. Its entries start below the top
  edge instead of against it.
- The menu for one file rises from the bottom edge as a sheet with its animation,
  instead of appearing as a dialog in the middle of the screen: the actions
  belong to the row the finger is on, and the sheet comes up from the edge the
  thumb is nearest. Choosing an action lets the sheet fall first and then does
  the thing, instead of the sheet vanishing mid-slide. The list of actions
  scrolls inside the sheet, so the last of them stay reachable on a short screen
  or at a large font. It has its own surface and
  text colours in Settings, separate from the rest of the app. It holds the
  places that are not about this folder: Favourites (his own, and the device's
  own folders), Collections, Index groups, History, Tools, Bin, the storage roots
  when there is more than one, the theme, and the access-mode switch. It covers
  part of the list instead of pushing it aside, so opening it never moves the
  files, and tapping anywhere else closes it.
- With something selected, the same row turns into the selection: the count and
  a way out at the leading end, the actions at the far end, away from the search
  button. Those actions scroll sideways rather than wrapping, so none of them
  can be pushed off a narrow screen.
- Sorting by name, size, type or date, ascending or descending, and Manual,
  where you drag rows into the order you want. Every sort groups folders above
  files, in both directions, and each group follows the active criterion. In
  Manual the criterion is your own arrangement, so folders keep the order you
  gave them and files keep theirs.
- The chosen sort itself is remembered too, one choice for the whole app: sort
  by date once and every folder opens that way next time.
- A manual arrangement is saved per folder, separately from the active sort.
  Switching to name or date and back returns the order you left, untouched:
  changing the sort never rewrites or clears it. Files that appeared since are
  listed after the arranged ones until you drag them in.
- Dragging is real drag and drop, in the list layout, with Manual chosen in the
  sort menu: pick a row up by the handle on its left, it lifts and follows your
  finger, and the rows it passes slide aside to make room. Let go and it stays
  where you dropped it, instead of swapping places with the row it landed on.
  The arrangement is saved as you move things.
- The grid drags too, by the handle on the tile. The tile follows
  your finger and lands in the slot under it when you let go. The other tiles
  stay where they are until then: the list slides its rows aside as you pass
  them, the grid does not, because in a grid every tile would have to move on two
  axes at once and a tile that jumps around under the finger is worse than one
  that waits.
- Favourites: pin a folder from its menu and it appears in the side sheet, so it
  is one tap away from anywhere. They survive restarts.
- What a row shows is his to set: Settings has a "What a row shows" section with
  Size, Date and Type, each a switch. The last one cannot be switched off, because
  a row with nothing under the name cannot be told apart from the next one.
- The folders the device already has are favourites without being asked for:
  Download, Documents, DCIM, Pictures, Music and Movies, as rows in the same
  Favourites list, because those are where people actually go. Each has a small
  cross that removes it, and a removal is remembered, so a folder he took away
  does not come back at the next launch. A folder he pinned himself is not listed
  twice: his own favourite wins.
- A favourite comes off the rail from the rail: every row in the Favourites list carries a
  cross, so a thing saved on the right is removed there rather than by finding it in its
  folder and unmarking it.
- Collections: named sets of shortcuts to files from different folders,
  opened from the side sheet. An item's menu has an Add to collection entry, one
  file can sit in several collections, and nothing is copied or moved.
- A collection opens as a place: its contents become the list, the breadcrumb
  carries its name, and its items open and are selected the way files in a folder
  are. The list is built when the place opens by asking the device for each file
  the collection points at, so a pointer whose file has gone is counted and named
  in a line instead of appearing as a row that opens into an error.
- A collection can be made from what he picked, in the same dialog that offers the ones he
  has: a name field and one button, and the files go in with it. Before, with no collection
  to pick from, the only way in was to cancel the selection, make a collection and select
  everything again.
- A collection carries an "Add files" button that opens a walk of the storage from inside
  the dialog: folders open, files are ticked, and one button puts them in. Before, filling a
  collection meant leaving it, finding the folder and selecting there.
- A whole selection goes into a collection in one action: the selection bar has "Add to a
  collection" (a list with a plus), which opens the same picker a single file uses and adds
  every selected item, then puts the selection away and says how many went in. Adding them
  one at a time was the only way before.
- Dragging a row in the manual arrangement keeps it in its own group only when the list
  is grouped: with folders first (or last) a folder dropped among the files lands on the
  nearest folder place instead of sliding away and snapping back, and with folders mixed
  in with files there is no such boundary, so a row stays exactly where it was dropped.
  The whole folder is arranged, so a file a tag filter or the hidden-file setting is
  keeping off the screen keeps its place while another is dragged.
- A drag follows the finger exactly: every place a movement earns is taken at once rather
  than one per frame, so a fast pull does not leave the rows shuffling after the finger has
  stopped, and the list scrolling under a held row carries the row with it instead of
  letting it drift off the finger and then trading places because of the drift.
- The tag filter offers only the tags something in the folder actually carries: a tag with
  nothing under it narrowed the list to nothing, which reads as a broken filter.
- The comparison is three parts rather than one column of signs: a band at the top for the
  lines both files hold, then one column for each file holding only its own, each saying how
  many lines it has and saying "Nothing" when it has none. In Arabic the two columns mirror,
  so the first file stays on the reading side.
- The compare button appears only when two files are picked and both can be read as text.
  Before, it was there whenever anything was selected and refused after the press.
- Arranging by hand works the same in the grid as in the list: every tile carries the same
  grab handle, the tile follows the finger and lands in the slot under it. It did nothing in
  the grid because the tile's own tap was taking the press the drag needed.
- A followed file now keeps a log, not only a notice: every change the app notices when it
  opens - edited, moved, renamed, gone - is written down with the moment it was seen and
  kept with the file it belongs to, up to a hundred lines. The notice on open is the newest
  line; the log is what he can come back to. A change the hash disproves (the date moved,
  the contents did not) is not written down at all.
- Everything followed is on one page, reached from the side menu: each followed folder or
  file with its newest line, opening to its whole log newest first, worded per kind - changed,
  added, not where it was last seen, renamed from, seen in, could not be checked. A change
  also lands in the history as its own kind of row ("<name> changed outside the app", tagged
  Tracked) with nothing to undo, because the app did not make that change.
- What the log will not claim: a look that does not find a file says it was not found where
  it was last seen, never that it was deleted, because absence in one look is not proof; a
  move is only ever written when the same file was seen somewhere else; and a look that could
  not happen at all - a server offline, a permission taken away, a folder that will not open -
  is written as exactly that, so an unreachable place can never read as an emptied one. The
  hash is taken only when the size or the modified time disagrees, which is what makes the
  check cheap and also means an edit that leaves both untouched is not noticed.
- A long press opens the action list in both views and in every sort, including while
  arranging: the drag has a handle of its own, so taking the long press away while arranging
  only left a tile he could not act on. He reported it in the grid.
- A drag follows the row he grabbed, not the place it was in, so a list rebuilt while his
  finger is down - counts arriving, a filter changing, a refresh - no longer moves a
  different row: that was the jump to another order and back, and the counts that changed
  under his hand. A lifted row draws above its neighbours, and the line between rows is drawn
  before the row so it no longer crosses one.
- A drag that reaches the top or the bottom of the screen scrolls the list under the
  finger, so a row can be taken to the very top or the very bottom of a long folder instead
  of only as far as the rows already on screen. The rows trade places on every frame of that
  scroll, not only when the finger moves, because there the list moves and the finger is
  still.
- Tapping Show old or Show new in the theme editor opens the thing that section colours -
  a list with a picked row, the file menu, a settings page - on a screen of its own, in that
  version, with a way back. Holding the button still compares in place, which is what it was
  for; the tap used to pin a version he could only see as settings rows.
- A build started from the side sheet runs on the app's own job, the same one the index page in
  Settings uses, so closing the sheet does not stop it and the bar on the main screen shows how
  far it has got. It used to run on the sheet's own job, which is why the sheet had to be waited
  on while the page in Settings did not.
- The guide is the last line in Settings: every button and feature the app has, grouped the way
  a person meets them - getting around, selecting, search, the index, archives, the bin and
  undo, hidden folders, and the settings themselves. Each line is a name and one sentence
  saying what it does, in the same words the screens use, so the label he reads in the guide is
  the label on the row. It is data rather than a wall of text, and two tests walk it: one reads
  every title and body in English, Arabic and German, and one fails if a line is still English
  in Arabic or German.
- Which actions the row above a selection offers is chosen in Settings, in its own section:
  each one has a switch, and copy, cut and delete have none because they always stay - a
  selection that cannot be moved or deleted is not a selection. The section says that in as
  many words rather than showing a switch that would refuse to move.
- While something is selected, a folder's icon is a way into that folder: the row still ticks,
  the icon walks in, and what is already picked stays picked. Before this a folder could be
  picked but not entered, so a selection one level down had to be made before starting.
- The list can be drawn with a row already lifted, which is how a screenshot shows the drag
  without a finger: the row the picture shows in the air is found by its id, the same way the
  drag finds it, so the render proves the row that moves is the one grabbed.
- In the index form the types are built one block per type: a block holds the extensions of
  one kind of thing, the kinds are chips that fill that block, and Add another type puts a new
  block in. What is saved is the same set of extensions as before - this is how he puts it
  together, not what it means.
- The search field takes filters as well as words: type:image, tag:work, in:DCIM, ext:pdf,
  after:2025, before:2025, size:>10mb, in any order and mixed with the words. A filter on its
  own is a search too - type:image on its own asks for every picture. A colon in a file name is
  part of the name, and a filter the app does not know is searched for as a word rather than
  quietly dropped.
- Each result says where the words were found - in the name, in the folder it is in, from its
  tag, from its type - so a surprising row can be explained instead of just distrusted.
- With the bin off, a delete keeps a copy of what it removed inside the app's own storage for
  five minutes: the file leaves its folder at once, as a delete should, and history offers the
  undo for as long as the copy is there. The row says how many minutes are left, and says so
  when they are up. After five minutes the bytes are dropped. A large delete says it is keeping
  a copy while it does it, so it never looks like a hang at the moment he expects the file to
  vanish. The copy lives with the app, is not encrypted, and the history row does not pretend
  it is a bin.
- Each folder an index covers says on its own row whether it brings what is under it: on means
  the whole tree, off means that folder alone. One group over a folder of loose files and a
  folder of finished work can now say different things for each, and the walk stops at the
  level the folder asks for instead of reading a tree nobody asked to index.
- A tag can be put on everything picked at once, from the selection row: the tags already in use
  are offered as chips so the same word is spelled the same way, a new one is typed once, and
  the same question takes a tag off the whole selection. It works across folders, because the
  selection does.
- The "Hide this folder" row in the side sheet is one of the sheet's own items now, with a
  switch in Settings beside the others, so it can be taken off the rail the same way.
- The Add button inside a collection picks folders as well as files: a folder is ticked like a
  file, and a small arrow on its row walks into it. A collection has always been able to hold a
  folder; the picker just could not offer one.
- Unpacking an archive is recorded in history as Unpacked, with what came out and where, and
  undo removes those files again. The line under it says what undo will do, as the other kinds
  do. Unpacking again is not offered from the redo, and it says so.
- The line under Arabic in Settings saying it reads right to left is gone: the interface turning
  around is visible, and saying so was a sentence about the language rather than about the app.
- The drag handles of the manual arrangement can be put away and brought back from the sort
  menu, so he arranges and then has the list to himself.
- The sort menu marks the active sort with a tick instead of the word "(current)", and every
  sort has its own word in the language that is on: Manual no longer carries a note in
  brackets, and none of them are English on an Arabic screen.
- A selection is not one folder's: he can pick in one folder, go to another and pick
  more, and the bar keeps counting all of it. The list button beside the count opens what
  is picked with the folder each item came from and an X on each row to take one back out.
  Because those files live in different folders, delete, copy and cut ask the storage for
  each one again first. A file another app removed, or moved to another folder, is dropped
  from the selection and counted in the message: this storage names a file by its path, so
  a moved file cannot be followed, and deleting whatever is at a reused path would be
  worse than saying it had gone.
- Deleting inside a collection takes the pointer away and leaves the file alone,
  and the message says so: a collection is a set of shortcuts, not a place where
  files disappear. The back arrow leaves the collection and returns to the folder
  it was opened from.
- A folder a collection holds opens inside the collection, under its name in the
  breadcrumb, and the collection's own crumb goes back to the collection's list
  rather than asking the folder provider about it: going back used to say the path
  was wrong and refuse to open. Inside that folder the rows are the folder's files,
  so deleting one deletes the file, and the collection's own list is the only place
  where deleting takes a pointer away.
- While he is inside a collection, the side sheet carries an Internal storage row
  under Collections, so the way back is a row he can see rather than a gesture he
  has to find.
- A favourite folder opens where it belongs: inside a collection, a folder the
  collection holds opens there, under the collection in the breadcrumb, and one it
  does not hold takes him back to the storage and opens it there, because opening a
  folder inside a collection it is not part of would be a lie about where he is.
- A pointer follows its file: moving or renaming something in storage updates every
  collection that held it, so the collection keeps showing the file and opens it at
  its new place instead of calling it gone. That covers every way a name or a place
  changes here: a plain rename, a rename by pattern, a paste that moves, and undoing
  either a rename or a move.
- Creating inside a collection puts the file in the collection's own folder and adds it
  to the collection, so it is in storage like any other file and shows where it was made.
  The folder is chosen in the Collections sheet: "Folder" on a collection sets or changes
  it, and a new collection can be given one before it is made, by walking the storage
  rather than typing a path. Until a collection has a folder, creating inside it says
  which folder it needs instead of doing nothing, which is what it used to do, and why
  the option looked broken. It says so before asking for a name: he was being asked to
  type one and only then told it could not be made.
- Pasting into a collection records one pointer for each item, never one for the
  whole paste, so removing one of them later leaves the others alone. Nothing on
  the device is copied or moved, and a name already in the collection is skipped
  and counted rather than added twice.
- Tags: an item's menu has a Tags entry. Add a new tag, or tap one that is
  already in use somewhere. When anything is tagged, a row of tag chips above
  the list narrows the folder to one tag; All drops the filter. Tags stay in the
  app and are never written into the files.
- Custom icons: an item's menu has an Icon entry. Choose one for that item
  alone, or for every file with the same extension (and for every folder, when
  the item is a folder). The item's own icon wins over the extension one, and
  both can be reset to the default. The choice is kept in the app and never
  written into the file.
- Rows of buttons wrap instead of running off the side of a dialog. Five tool
  names and the three icon choices are wider than a phone, and a control that has
  been pushed past the edge is a control that is not there.
- A picture of your own can be the icon, not only the built-in set: the icon
  sheet offers "Use a picture" for the item and for its extension, and the
  picture is drawn where the built-in icon would be. The picture is copied into
  the app's own storage rather than kept as the address the picker handed over,
  for the same reason the background picture is: an address is only readable
  while the screen that asked for it is alive, and an icon that turns into a blank
  square the next morning is worse than no picture at all. Changing an icon
  removes the copy it no longer points at, so the copies cannot pile up for the
  life of the app. The sheet is in two
  halves, "This item only" and then the extension heading, "Every .txt file" or
  "Every folder", each with the same picture button, so the two choices are not
  one list to be read twice. Each grid of built-in drawings is bounded in height
  and the sheet scrolls: an unbounded grid took every pixel the dialog had, which
  pushed the second half's picture button below the fold where it could not be
  reached. The picture in use is shown next to the button that
  chose it. The app asks Android to
  keep read access to that picture, so the icon survives a restart instead of
  turning into a blank square; if the picture is gone anyway, the file shows its
  usual icon again.
- A search reaches this folder by default, and one tap on "This storage" widens
  the same scan to the whole place you opened, which is the question behind
  "where did that file go?". The wider scan gets more room, because a device tree
  is deeper and wider than one folder and stopping at the first few thousand
  entries would answer "no matches" to a file that is there. The summary says how
  many items were scanned and whether the scan stopped early.
- Search results can be narrowed to one kind of thing with a row of chips:
  All, Folders, Files, Pictures, Text, Audio, Video, Archives. The chips filter
  what the scan already found rather than searching again, so narrowing never
  starts a second walk of the folders.
- Search the current folder and everything under it. The scan runs live and is
  bounded: 8 levels deep, 5000 items, 200 results, and it stores nothing, so its
  results reflect the disk at the moment you ask. The line under the count says
  so: "Live scan of the folders as they are now".
- A result that came from the index is checked against the device before it is
  opened, because a file can move or go after the index was written. A file that
  is still there opens as usual; one that is not says "Gone: it has moved or been
  deleted since the index was built", leaves the list, and is dropped from the
  index so the same dead row cannot come back. That is the only change the
  browser ever makes to the index, and it only ever removes.
- Three buttons above the results choose how the question is answered:
  "Smart scan", "Scan in" and "Full scan". Smart scan is what runs when nobody touches them.
  Smart scan asks the indexes first, newest build first, and then walks the
  folders for the rest whether the indexes had anything or not, because an index
  only knows the files that were there when it was built: what it found comes
  first and the folders add what it did not have, with a line saying so. When
  every index comes back empty the line says "Nothing in the indexes, so this is
  a live scan of the folders". "Scan in" points at one named
  index, shows its name as a chip, and answers from that index alone with no
  falling back, because that is what it says. Pointing "Scan in" at nothing says
  "Choose an index to search in" instead of searching somewhere else. "Full scan" ignores the
  indexes entirely and walks from the folder he is standing in, everything under it: at the
  top of a storage that is the whole device, because that is the folder he is in. It walked
  the whole device wherever he stood when it was first built, and he asked for it to follow
  him instead. It is bounded like the other scans, but far wider -
  sixty-four levels, two hundred thousand entries, two thousand results - because those
  bounds are there to stop a tree that loops, not to shorten the answer, and when it does
  reach one the outcome says it stopped early instead of presenting a partial walk as the
  whole device.
- Only one search reports at a time. A full scan says how far it has got while it runs
  ("Full scan: 1,240 items looked at so far"), and starting it puts away the fingerprint
  search's bar, because two searches reporting on the same screen at once is a screen that
  cannot be read. Starting a fingerprint search puts the scan away in the same way.
- A search he runs often can be kept: a chip above the results saves the whole question,
  filters and all, under a name he chooses, and tapping that chip later puts the words back
  in the field and runs it. Each chip carries a small cross that removes it. Saving the same
  question twice replaces the name rather than making two rows, and forty is the most the
  list holds. The saved searches are his rather than the folder's, so the same
  "type:pdf in:Work" is there in every place he opens.
- Every result says why it is there, in a small line under its name: "in the name",
  "in the folder it is in", "from its tag", "from its type". A list of files that match
  without saying how is a list he has to open one by one to trust, and the line answers
  the question he is actually asking: why is this here. It is translated into all three
  languages, and it reads at a glance next to the path line under it.
- The results come back best first rather than in the order the folders were walked.
  Three things decide it, in the order a person would use them: how well the name
  matches what he typed (a name that starts with the words, then a word inside it, then
  the folder it sits in), how recently the file changed, and how often he has opened it
  before - each open counts a little, up to ten, after which more opens say nothing new.
  A folder and a file that match equally well put the folder first, because a folder is
  a place he can go. The counts are kept per place, so the same file id in two places is
  two different files, and the least-opened ones are dropped once the store holds two
  thousand.
- The history page is a page of events: whether the app keeps a record at all, and how many
  operations it keeps, moved into Settings under History, where the rest of the settings are.
  The page still says where they went.
- Undoing something leaves it redoable for five minutes: the history page shows what was
  just undone with a Redo button, and the redo does the same work again from the facts the
  history kept - a rename renamed back, a move or a copy made again from where the files
  came from. A create or a delete says plainly that it cannot be redone rather than
  pretending. After five minutes the offer goes, and asking later says why.
- The count line says which promise it is keeping, in three cases: a live scan
  ("7 matches in 412 items"), a smart scan across the indexes ("3 matches in the
  2 indexes"), and a scan inside one ("2 matches in Python files"). The line
  under it says which indexes answered and how old the newest is: "From 2
  indexes, the newest 120 items, built 2 hours ago".
- How far a search reaches is only offered for a smart scan, because an index
  answers for what it was built to cover.


**The search index**

- Indexes are named groups, because one index of everything was the wrong shape.
  A group has a name he gives it, a scope, its own update mode and its own last
  build. One group can be his .py files rebuilt only when he asks; another can be
  two folders rebuilding every week.
- A group's scope is what he picks: everything the app can reach, one or more
  folders and everything inside them, or files of chosen extensions. A folder
  group covers as many folders as he adds, because the case he described was
  exactly that: one group over folder 1 and folder 2. A build starts its walk at
  each of those folders rather than at the top of the storage, so choosing two
  folders walks two trees and nothing else.
- Changing a group's scope empties what it holds as it is saved, because those entries
  were found in folders the group no longer covers: keeping them would answer a search
  with files the group does not include. Changing its name or its rebuild schedule keeps
  the entries, since it still describes the same folders, and a group that is emptied
  says so and is built again on its next build.
- Limiting a group to types is done by picking kinds of file - Photos, Videos, Music,
  Documents, Archives, Code, Apps - and the extensions behind each are filled in for him;
  the extension field is still there for anything the kinds do not name. Before, saying
  "photos" meant knowing and typing ten extensions.
- A group's update mode is manual, where he rebuilds it himself, or automatic,
  where he picks how often: every time the app opens, every hour, every day or
  every week. "Never" is not a frequency; it is the manual mode, which is a
  different question, and keeping them apart stops the setting reading as one
  list where one entry is not a frequency at all.
- A build runs on its own, not on the screen that started it: closing the index page or
  going back to the files does not stop it, and the main screen carries a line above the
  list while it runs ("Building Everything: 1,240 items so far") and for a few seconds
  after it lands ("Index built: Everything, 4,120 items"). Asking for a second build
  while one is running says one is already going rather than starting a second walk of
  the phone.
- A rebuild says what it changed: the line that lands reads "Photos: 3 items (2 new,
  1 already there)". The count of what was already there is read from the rows before
  they are replaced, which is the only record of the previous build. A first build has
  nothing to compare with, so it says nothing about new or old rather than calling
  every item new.
- A build replaces that group's rows in one transaction, and records when it ran
  and how many items it holds. A group half written would answer with half a
  device, so either the new build lands or the old one stays.
- A build is a bounded walk, for the same reason the live scan is: 32 levels deep
  and fifty thousand items. When it stops at either limit it says it stopped
  early instead of presenting a partial group as a whole one.
- A folder it cannot read is counted and skipped, and the walk carries on. One
  refused folder does not cost the rest of the group.
- The walk visits every folder even when the scope is narrow, because a folder
  that is not written down can hold one that is.
- One file can sit in several groups and is only ever offered once in the
  results: two rows for one file would look like two files.
- A result that came from a group is checked against the device before it is
  opened, because a file can move or go after the group was built. A file that is
  still there opens as usual; one that is not says "Gone: it has moved or been
  deleted since the index was built", leaves the list, and is dropped from every
  group that held it, so the same dead row cannot come back. That is the only
  change the browser ever makes to an index, and it only ever removes.
- A fingerprint search is a job of its own, not a state of the panel it was started from. It
  keeps running while he browses, and a bar on the main screen says so while it works ("Looking
  for that fingerprint: 320 files hashed") with a bar that moves, because hashing has no total to
  divide by. When it lands the line stays: "Fingerprint search: 2 files found, tap to open" takes
  him back to the matches, which are still in the panel, and a search that found nothing says so
  with a way to close it. A search that failed clears the bar rather than reading as "nothing
  found".
- A search has an allowance, because hashing a whole phone is not instant, and it says when it
  ran out instead of stopping at a number as if it had finished: "Stopped after 900 files: it has
  not looked everywhere yet", with Carry on. Carrying on steps over the files the last run already
  read and hashes the next lot, adding what it finds to what it already found, and each carry-on
  doubles the allowance, so a phone bigger than the last round takes one more tap rather than a
  new search. The panel it was started from says the same thing and points at the bar, which is
  where the way on is.
- The search runs on a job of its own rather than the app's one operation job. Every other action
  cancels that one, and a search any tap could end is the halt he reported: it stopped because
  something else started, not because it had finished.
- The groups themselves are stored in a SQLite table beside their entries, so a
  build, a rename of a group and a deletion are each one transaction.
- Index groups are reached two ways, and both edit the same groups. The Index
  groups row in the side sheet opens a sheet the way Tools does, a little taller
  than half the screen, with each index and Rebuild, Change and Delete, and a way
  on to the full page. The Index groups row in Settings opens that full page,
  which is where the longer explanations live. Neither replaces the other.
- The page lists each index with what it covers, when it rebuilds and how old its
  build is, and offers Rebuild, Change and Delete on each row. A new index takes a
  name, a scope and an update mode: everything, a list of folders, or a list of
  types; then either "only when I rebuild it" or a frequency.
- Folders are chosen by walking to them: the form opens a picker that browses the
  storage from the top, ticks a folder where it is found, and keeps it ticked when
  he goes into it to find another. The top of the storage is a row like any other,
  so "everything plus one folder elsewhere" is one group and no exception.
  "Add the one I am in" is there for the folder the browser is showing, and any
  folder in the list can be removed again. A name
  that is blank or already taken is refused with the reason instead of saving a
  row nobody can tell apart.
- A build from that page walks for real and reports what it did: how many items it
  wrote, whether it stopped at the limit, and how many folders it could not read.
- A group set to automatic is rebuilt when the app opens, if its period has
  passed or if it is set to every time the app opens. A manual group is never
  rebuilt behind his back. There is no background scheduler: an automatic group
  catches up at the next opening, which is when a search would have wanted it
  anyway.

**Operations that do not finish**

- Every copy, move and delete is written into an operation journal before it
  touches a file, and closed with what actually happened. The journal is a
  SQLite table in the app's own storage, one small transaction per write, and it
  holds no file contents and no credentials: the operation, the names involved,
  how many items were meant, how many finished, how many failed, and when.
- On startup the app reads the journal quietly. If nothing was left unfinished
  it says nothing at all. If an operation was interrupted, it says what was being
  done, how far it got, and what it cannot prove: an operation whose worker
  stopped without an error is never reported as done, the items it never reported
  on are called unknown rather than finished.
- The notice offers only what the app can carry out: keep what finished, or
  dismiss it. Closing it records the operation as partly done, or as failed when
  nothing had finished, so it is explained once and then stays in the history
  rather than coming back every launch.
- The journal is bounded: finished entries are trimmed to the newest fifty on
  every launch, and an entry whose outcome is unknown is never trimmed, because
  it is the only record of what happened.
- Dismissing the notice does not lose it: the operation history lists every
  journal entry that was not a plain success, with its state in words and how far
  it got, so an operation that was interrupted on Tuesday is still readable on
  Friday. Running the operation again from the
  notice is not offered yet, because the request behind it is not stored, and an
  offer the app cannot keep would be worse than no offer.
- Progress is written down as it happens, not only at the end. Without that, an
  operation that stopped in the middle would be recorded as having done nothing,
  and the next launch would say "nothing had been changed yet" about a folder
  that had already lost half its files. The notice now says how many items were
  reached and calls the rest unknown.
- An entry is closed however the work ends, including when the storage layer
  throws: an operation that failed outright is recorded as failed, not left
  looking interrupted, because "we do not know what happened" is a worse answer
  than "it failed" when the app does know.
- A rename by pattern is journaled as well, because it is a list of renames and
  can stop with some of them applied.
- Archive work is journaled too: creating a ZIP and extracting one are written
  down before they start, closed as done when they finish, as stopped when they
  are cancelled, and as needing recovery when they fail, because a half-written
  archive or a half-filled folder is exactly the case that cannot be described
  after the fact by guessing. Extraction counts the entries it has written as it
  goes, for the same reason the copy path does.

**File operations**

- Create a folder, or an empty file, from the New button above the list. An empty
  folder also offers both directly, so the first thing in it is one tap away. A new
  file takes its type from its extension, and a name with no extension is made
  as text.
- Rename, delete, open a file in another app, share through the Android share
  sheet.
- Multi-select with select all, and a clipboard that survives navigating to
  another folder, so copy and move work between folders.
- Under each folder, at the far end of the line that carries its date, the number
  of folders directly inside it: "3 folders". The count is read after the list is
  on screen and fills in as it arrives, so opening a folder never waits for it, and
  a count that belongs to a folder he has already left is dropped.
- A details sheet for any item: type, size, modified date, location, MIME
  type, and whether it can be written to. For a folder it also says what the
  folder holds: how many files and folders inside it and how much they weigh,
  counted by a bounded walk that says "at least" when it stopped early. The body
  of a dialog scrolls once it is taller than the room under its title, so a long
  path or a long explanation costs a scroll instead of pushing the last line and
  the buttons past the bottom edge.
- Files stream in 64 KB chunks, so a large file is never loaded into memory
  and the interface stays responsive.
- A running copy, move, ZIP or delete shows a percentage when the total size
  is known, which item it is on, and a Cancel button that stops it after the
  current chunk. Cancelling keeps whatever finished and says so.
- A move copies first and deletes the source only after that item copied. If a
  copy fails, the original is left alone.
- Deleting asks first and says plainly that the files leave the device.
- Pasting into a folder that already holds that name renames the new copy
  ("report (1).pdf") instead of overwriting anything.
- A batch reports per-item results, so a partly failed batch is shown as
  partly failed instead of as a success.
- Compare: two text files are shown as one column with a sign on every line that
  only exists in one of them. A folder, a picture, or a file that cannot be read as
  text is refused with a sentence saying why.
- Compare takes more than two files as well: the first file is the measure and every
  other file gets a panel of its own beside it, in a row he can scroll sideways. All,
  differences and same, and the strictness choices, reach every panel, so the filter
  he picks is the filter he sees; editing a line and matching the two files are a
  question about a pair, so they are off rather than doing nothing.
- Batch rename: with files selected, the rename-by-pattern button opens a sheet
  with a pattern field and a preview of every new name. {name} is the name
  without its extension, {ext} the extension, {n} a counter from 1. A block is
  arithmetic as well as text: numbers add, subtract, multiply and divide, a
  bracket groups, and multiplication comes before addition, so {n*2} and
  {(n+1)*2} both work. A clash, a slash, or a pattern that leaves a name empty is
  shown on the row that has it and the button stays off, so a batch never
  renames half of a selection.
- A Tags entry in the side menu opens a page holding every tag in the app: the files
  carrying it, where each one is, and the collection that holds it, with everything else
  left as it was. A tag is stored against an item id, and an id cannot say where a file
  lives, so the name and the place are written down at the moment something is tagged; an
  item tagged before that was recorded says the place was not recorded rather than showing
  an id.
- A text file opens in a page of its own and is edited there, and what counts as text is
  read from the file rather than from its name: a `.py`, a `.cpp` or any other source file
  opens, because its bytes are text, and a file called `.txt` whose bytes are a picture or an
  archive opens saying it is not text instead of showing nonsense he could type over and
  save. The test is the one the comparison already used - no zero bytes and almost no control
  characters in the first few kilobytes, with a UTF-16 byte order mark counted as text - and
  a note saved in another code page still opens, because the editor asks only whether the
  bytes look like text, not which encoding they are in. It also has find and replace:
  a word typed once is changed everywhere in the file with one press, with the count of what
  will change shown before he presses it. The search is the text itself rather than a
  pattern, so a full stop or a bracket is not read as anything but itself, and it is
  case-sensitive unless he turns that off. An empty search changes nothing. He asked for
  this one and it had been missed.
- Any file at all can be handed to Catfe, and the app decides what it is from the file's own
  bytes rather than from the label the other app put on it: the first kilobyte is read, a zip,
  7z, rar or tar is recognised by its own signature, text is recognised by having no binary
  in it, and a name ending in `.cat` is a rule whatever it contains. The manifest no longer
  enumerates types, so Catfe is in the open-with list for everything; what it does with the
  file follows from what the file is, and a file it cannot show says so by name instead of
  opening an empty screen. The route is written down before anything acts on it - the action,
  the type, the name, what the bytes said, which route took it - and the read's own outcome
  afterwards, which is what Settings shows under "Opening from other apps".
- A text file opened from another app opens in that same page: Catfe is in the system's
  open-with list for the whole text family, by type and by ending, and the file is read and
  written back through the permission Android granted for it, so the note he edits is the
  note he opened. He reported this not working: the app answered the open-with list but
  then decided for itself whether the document was text, and a document sent as text/csv or
  text/html, or with a uri that carries no name at all, was refused and left him in the
  browser. That decision now trusts the app that offered it, and a document that cannot be
  read at all says so instead of waiting on a page that never opens.
- A row in the history can be saved, and the saved ones have a tab of their own: History
  and Saved are two screens rather than one list with a part on top, so what he marked is
  not something to scroll past everything that happened since. A saved row is the same row
  marked rather than a copy, so its undo still works and it still says what happened, and
  it is never dropped to make room for a newer one. He asked for exactly this: a tab that
  opens its own screen with the saved ones in it. The kind filter above reaches every part
  of the history, so choosing Copied changes what Saved shows as well as what happened.
- History rows can be hidden as well as deleted: picking rows offers Hide beside Delete, and
  hiding is not deleting - the row leaves the record and comes back from a Hidden tab that
  appears only while something is hidden, with everything it knew and its undo intact.
- History: a button in the top bar lists what the app has done lately, newest
  first, with Undo where undo is honest. A rename goes back to its old name, a
  move goes back where it came from, a copy has its copies deleted, and a file or
  folder the app created is deleted again. A delete is listed and says plainly
  that it cannot be undone, because there is no recycle bin and those files have
  left the device.
- Copy path: an item's menu puts its folder path on the clipboard, built from the
  breadcrumbs on screen rather than from a provider id, so it is something he can
  paste somewhere else and read.
- Preview: a file's menu has a Preview entry. Pictures are shown in place, and
  text files from their start, in a monospaced font. Anything else says it cannot
  be drawn here and points at Open. A picture too large to decode, or text past
  64 KB, is refused with a reason instead of freezing the app.
- A ZIP or a 7z can be looked into from the preview without unpacking it: the
  entries and their sizes are listed, up to five hundred of them, and the line
  above the list says that looking inside costs nothing on the device. Only the
  entry names and sizes are read; nothing is written anywhere.
- A ZIP or a 7z opened from another app can be handed to Catfe: it appears in the
  system's open-with list for both formats, by mime type and by file ending,
  because a file manager often passes `application/octet-stream` with a `.zip`
  name. What arrives is read through the permission Android grants for that one
  file, its contents are listed the same way the in-app preview lists them, and
  nothing is copied into the app or unpacked. Extracting from that hand-over is
  not offered: it would need a folder to write into, and the other app never
  supplies one.
- SFTP connections, in Settings: a list of saved servers with their name,
  `user@host:port`, when each was last opened ("Last opened 2 days ago", or "Never
  opened" for one that has not been), and whether a password or a key is kept for each;
  Add, Change and Delete,
  and a "Forget everything" that removes every connection and destroys the key that
  sealed their passwords. The password field is masked and the screen refuses
  screenshots while it is open. Two checks, and each says what it proves. "Check the
  server" in the editor opens a plain connection and reads what the server answers,
  which shows the address is reachable and speaks SSH; it does not test the password.
  "Test the login" on a saved server signs in with the kept password and reads the top
  folder, which proves the address, the server's key and the password together, and
  that the account may list a folder. It does not prove the account may write, and it
  does not touch a file to find out. A connection is dated only by a sign-in that
  actually worked, whether that was opening it or testing it: an attempt that never got
  in is not a use. Browsing a server, moving files over it, renaming and deleting there
  and signing in with a key are all built.
- Neither the Automations screen nor its side sheet scrolls itself: Settings scrolls
  the section, and a scroll inside a scroll in the same direction is measured with an
  unbounded height, which Compose refuses by throwing. That threw the moment the screen
  was opened, which took the app down with it.
- Every automation run is written down, not only shown once: a run record holds the
  rule's name and schema version as they were when it started, when it started and
  ended, how many files the walk looked at, and one row per file saying what was done
  to it or why it was refused. A run that refused some files and did others is recorded
  as partly succeeded rather than folded into either answer. A run the app was killed
  in the middle of is kept as still running, and the newest 200 runs are kept with the
  oldest dropped.
- "What the rules did" in the Automations section lists those runs, newest first, and
  each one opens its own page: every file it touched or refused, in the order it
  happened, with the reason for a refusal and the path. A run that started and never
  finished says so in as many words, and says that some files may have been done.
- A copy that fails is tried once more before the run gives up, because a card being
  written to by something else for a moment is not the same as a copy that cannot work.
  The half-written file is removed before the second attempt, so nothing is ever appended
  to a partial copy, and the result says "on attempt 2" when that is what made it work. A
  refusal that is a decision - a name taken, a folder missing, a file that is not ours to
  touch - is never retried, so a retry can never become a loop.
- A run the app was killed in the middle of is closed the next time the app opens: it is
  marked as needing a look, it keeps the files it did reach, and it keeps saying it never
  finished rather than inventing an end time. Nothing claims a clean run that may not have
  been one, and nothing calls it a failure that may not have been one either.
- When a move finds the name already taken in the destination, the rule decides what
  happens: leave the file where it is, which is the default, or rename the one moving in
  in the "(1)" way a file manager uses, so both files are kept. There is no replace in
  either case, and a copy already renames the incoming file for the same reason.
- Automations can be stopped. A switch at the top of the section pauses everything at
  once: a rule he presses, the folder watch and the periodic check, and it stays paused
  after the app is closed, because a pause a restart clears is not a pause. A rule that is
  running shows Stop, and pressing it stops the run between files rather than in the middle
  of one, so no file is left half copied; the run is then recorded as cancelled with the
  files it did reach.
- A save that changes a rule keeps the shape it had before, and the builder lists those
  earlier versions with the time each was replaced. Restoring one puts it in the form to be
  looked at and saved like any other change; nothing is saved by restoring. The last ten
  shapes are kept, and saving an unchanged rule keeps none, so the list is changes rather
  than saves.
- A name, a type or a folder condition can be a regular expression, for the names a plain
  comparison cannot describe: screenshots that end in a timestamp, invoices numbered by
  year. A pattern that does not compile matches nothing instead of throwing in the middle of
  a run, and the builder refuses to save one, so an expression that would silently match
  nothing cannot be mistaken for a rule that works.
- A rule can be tried against a folder it does not watch: "Try it on a folder" picks one,
  previews the rule against it and says so, without adding that folder to the rule and
  without changing a single file. That is how a rule is tested before it is pointed at the
  folder it will actually act on.
- The preview also says what the files add up to and which names are already taken in the
  destination, so a run that would refuse half its matches is visible before it runs rather
  than in the record afterwards. It fills a dated destination the same way the run does, so
  the conflict it counts is the conflict the run would meet.
- The dry run says why each file matched: the conditions it met, in the same words the
  builder uses, or the condition that stopped it for a file that did not match. The
  explanation comes from the same evaluator the run uses, so the reason shown is the reason
  it acts on rather than a second opinion, and there is a test that holds the two together.
  With more than one block, it says which block took the file.
- A run can be shared as text: the rule, the time, the state and one line per file, handed
  to whatever he picks (a message, a note, a mail). It is the same record the screen shows,
  so a shared run cannot claim more than the record holds, and a folder the run could not
  read is in the text too.
- Those totals also carry how long a run takes on average, taken only from the runs that
  finished, and how many finished with nothing refused. A run cut short has no duration and
  is not averaged in, which is why the number is an average of what completed rather than of
  what was attempted.
- The runs screen adds the kept runs up per rule: how many runs, how many files matched,
  how many actions worked and how many were refused, the share that worked, and the
  refusal seen most often. It is added up from the run records themselves, so a run that
  has been dropped from the list is not in the numbers, and the screen says that.
- A rule's notification says what happened in numbers, in the order the plan shows them:
  how many files matched, how many were done, how many were refused, and whether the run
  was stopped early. Tapping it opens that run's own page, not the top of the list.
- Each rule in the list says what is worth a second look, from its own last few runs: it
  no longer passes its own checks, a folder it needs could not be read, a run stopped
  before finishing, the recent runs all had files they could not do, or it matched nothing
  after matching plenty the run before. A rule that has never run says that too. Nothing
  is changed or stopped by any of it; it is said so it can be seen.
- While a run holds the gate, the section says so: the rule running now, and the rules
  waiting behind it by name. A rule that is waiting is not a rule that failed to run, and
  the difference has to be visible rather than guessed at.
- Every run goes through one gate, whether he pressed Run or a folder change started it, so
  two rules never act on the same folder at the same moment: the second waits for the
  first instead of running beside it.
- The rules can leave and come back as a file: "Export the rules" writes them to a file he
  chooses, holding the rules and nothing else (no run history, no passwords), and "Bring
  rules in" reads one back. Everything imported arrives switched off, so nothing acts until
  he turns it on and saves it; a rule whose shape this build does not know, and a whole file
  made by a newer version of the app, are refused with the reason rather than guessed at.
- Three templates are offered under the rules: Old APKs (APKs unchanged for a week, into
  the bin, where they can be given back), Screenshots (name contains "screenshot", moved
  into a folder he picks, because a template that guessed where his screenshots go would
  be deciding something only he knows), and Organize by date (pictures into
  Pictures/By date/{year}/{month}). A template opens in the builder with everything set
  and nothing running: he still has to save it, and the builder says what is missing.
- A rule can be duplicated: the copy gets a new id, the name with " (copy)" after it, and
  arrives switched off, because a copy is made to be changed and a rule that starts acting
  the moment it is created is the one way a copy could touch files before anyone read it.
- Each template says what kind it is (Storage, Organization) and where it came from: the
  built-in ones say so, and a template of his own says when he saved it, so a template
  never appears without saying who wrote it.
- Templates can also come from a public GitHub repository he names: "Connect a GitHub
  repository" takes `owner/name` (or the repository's address), reads the `manifest.json`
  at its root, and lists what that repository offers with its category, version and file.
  Picking one fetches that one file, reads it as a rule file, and shows what it would do
  and anything wrong with it. "Import as a draft" opens it in the builder switched off and
  unsaved, so nothing from a repository can act until he has read it, saved it and pressed
  Run. What a repository cannot do: reach his files when it is read, change the app's
  permissions or safety rules, or be trusted because it is on GitHub. A manifest from a
  newer Catfe, an entry for a newer or older rule shape, a file path that leaves the
  repository, and a file that is not a rule file are each refused with the reason, one
  entry at a time, so one bad template does not hide the rest. The format:
  `{"format":1,"templates":[{"id","name","summary","category","version","file",
  "schemaVersion","minAppVersion"}]}`, with each `file` holding the same JSON "Export the
  rules" writes for a single rule. This repository carries one: `manifest.json` at its root
  and three starter templates under `templates/`, so the feature can be tried against a
  repository that is known to work. An entry may also carry `"requires": [...]` naming the
  capabilities it needs; a build that does not have one refuses that entry by name instead
  of importing a rule that would quietly do less than the template says.
- One of his own rules can be kept as a template: "Save a rule as a template" copies the
  rule with a name and a one-line description he sets, and it appears under "Your
  templates" with the three built-in ones. Using one opens the builder with a switched-off
  copy that arrives switched off and marked for a dry run: the builder refuses to save it
  switched on until "Show what it would match" has been pressed once, so a rule that came
  from a template is always looked at on his own folders before it acts. Deleting a template leaves
  the rule it came from untouched. "Share it as a file" writes a saved template out as a
  rule file, which "Bring rules in" reads back on any phone, switched off.
- What came from a repository is remembered: a template he already imported says which
  version he has and when he imported it, and when the repository has moved on it says
  which version the repository offers now. Nothing is updated behind his back; he decides.
- A copy made in a run is read back before that same run deletes the original for good:
  the copy is compared with the source by size and by SHA-256, and if it is missing, a
  different size or different bytes, the original stays and the run says why. A delete
  is the one action that cannot be undone, so a copy that reported the right size is not
  taken as proof that the copy is right.
- A move or a copy can put the date in the destination: {year} and {month} are filled in
  from the file's own date, not from today's, so a photo taken in March lands in March
  even when the rule runs in December.
- A rule can unpack a ZIP into a folder of its own in a folder he picks. The archive stays
  where it is, the entry paths inside are checked by the extractor before anything is
  written, so an archive cannot write outside the folder it was told to unpack into, and a
  file that is not really an archive is refused rather than leaving a half-made folder.
- A rule can compress a file into a ZIP of its own in a folder he picks. One archive per
  file rather than one per run, because a run records what happened to each file and a
  single archive would leave every file but one with no result of its own. The file itself
  stays where it is: this is the one action that adds something without moving anything, and
  the history can delete the archives a run made.
- A rule can mark a file as well as move it: add a tag, add it to the favourites, or add
  it to a collection. These go through the app's own stores under the filesystem
  provider, so a tag a rule adds is the tag the file shows when it is opened, and a
  collection is made if it is not there yet. They only ever add: there is no action that
  removes a tag, a favourite or a collection entry, because a rule that could clear a list
  he built by hand could undo his own work without being asked.
- The first stage of the plan has its proof as a test rather than as a claim: twenty
  files in a folder, a rule that moves them into another folder, and one of them already
  taken in the destination so its move has to be refused. Nineteen move, the twentieth
  stays where it was with its reason recorded, the file already in the destination is
  untouched, and the run reads back from storage as partly succeeded with twenty file
  results, one of them refused by name.
- A rule can move a file into a folder as well as copy it: the file leaves where it is
  and lands in the folder chosen. A name already taken in the destination is refused with
  the reason, never replaced, and a file already in that folder is refused too. A move
  across storage cannot be a rename, so it is a copy, a check that the copy is the same
  size, and only then the removal of the original; if the original cannot be removed the
  run says both are there rather than claiming a clean move. The history keeps the move,
  so it can be undone.
- A folder a rule cannot read is refused by name, never read as empty. The preview and
  the run both say which folders were not looked inside, and the run record keeps them.
  A run that could not look inside any of its folders is recorded as needing a look
  rather than as a run that found nothing, because a refused permission is not a clean
  result.
- A rule carries a schema version and the stored list carries its own format number, so
  a list written by an earlier build is read as it is instead of being found empty. A
  rule written before there was a version is read as version 1, which is the only shape
  those builds wrote.

- A Backup section in Settings saves the parts he ticks: themes, automations, index
  groups, the saved servers, and the general app settings. Everything is ticked to begin
  with and a part he does not want is one tap away. The file goes wherever the system save
  dialog is pointed and holds nothing but the parts chosen.
- "Bring a backup back" reads a saved file, lists the parts it holds, and lets him tick
  which ones to bring back: only those are replaced, and each ticked part says in words
  what it overwrites before the button is pressed. Index groups come back as the groups
  and what each covers, not as their contents, because an index is built again rather than
  copied. Everything else on the phone is left alone, and nothing on his files is touched.
  Afterwards the app asks to be reopened, because every screen reads these settings when it
  starts.
- A backup never holds a password, a private key or a key passphrase: those are sealed to
  this phone and cannot leave it, so a saved server needs its secret typed once on a new
  phone. A file written by a later version of the app is refused rather than half read, and
  a file from the first version of the format still reads as its parts.
- The round trip is tested against real preferences on a real Android runtime: save two
  parts, clear everything the way an uninstall does, restore, and check they are back and
  that a part he did not tick is untouched.
- Automations also have a row in the side sheet: the rules with their switch and a
  last-run line ("Ran 5 minutes ago: 12 changes, 2 refused", or "Never run"), and
  a way into Settings for the full builder.
- Automations, in Settings, in three tabs - the rules, the templates, and the script.
  A rule has a name, a colour and an icon, the folders it works in, whether subfolders
  count, when it runs, the conditions it matches and the actions it takes. The conditions
  are blocks: conditions inside a block all have to hold, a file matches when any one block
  holds, and a block can be negated. A condition is a field (name, type, folder, size,
  modified, in the bin, contents), a comparison and a value. Actions come from one open
  list, so each action brings its own fields, and each declares whether it can be undone
  before it runs: move to the bin, rename by pattern, copy to a folder, send a
  notification, write a report, and put the file in the delete queue.
- **No rule deletes a file.** A rule that says delete puts the file in the delete queue
  instead, which lives inside the bin: the file stays exactly where it is until he answers.
  Each waiting line carries the rule's name and the condition that caught it; he ticks what
  he means and answers delete, keep, or not sure. Approving copies the file into the bin
  first and removes it only once the bin has it; a keep is remembered per rule and per file,
  so that rule does not ask again; not sure leaves it waiting. The app says when it opens
  that something is waiting, and one tap takes him there. Deleting for good happens by hand,
  from the bin.
- **One stored rule, three ways to write it.** The templates, the visual builder and
  CatScript all produce the same rule, and every one of them goes through the same path:
  a plan decides the files and the operations without touching anything, he approves it,
  and the executor runs the plan and nothing else. That is why a preview cannot disagree
  with a run, and why a rule cannot skip the approval.
- A rule can be looked at before it is trusted: "Show what it would match" walks the
  folders, applies the conditions and lists the files it would touch, with the actions in
  the order they would happen, and changes nothing at all. The builder also shows a live
  count that updates while he edits, and a "Test data" button that tries the rule on a fake
  folder built to answer honestly - files that match, files that just miss an age or size
  boundary, two copies of one content, a series, two files that want the same name, a file
  of the wrong type, a folder and an empty folder.
- A rule can be about sets rather than single files: `group by hash` keeps one of each
  duplicate, `group by name_before("-")` keeps the newest of a series, and everything set
  aside is listed with its reason.
- CatScript, the third tab: one rule as text. `rule "old apks" { when every week, from
  "Download" recursive, where ext == "apk" and age > 7d, do quarantine, do notify "{count}
  moved", limit 200 }`. The editor reads as he types, colours the words by what they are,
  offers the words and the real folder names, and puts each problem under the field with its
  line and column and what to type instead ("moev is not an action, did you mean move?").
  The language is declarative on purpose - no loops, no commands, no network, no permanent
  delete - so a dry run can show everything a script could do. A rule saved from a script
  arrives switched off and waiting for a dry run, and a `.cat` file tapped in another app
  opens in the editor. Anything the builder makes is shown as a script too, and a rule the
  language cannot say yet says so in words rather than being shown as code that would mean
  something else.
- The guide has an automations part, in all three languages, linked from the automations
  screen: what a rule is, when it runs, what it does, the delete queue, keeping one of each
  set, the test data, and the language with its errors.
- Launcher shortcuts, from a long press on the app icon: Search, Index groups,
  Automations, Collections, Bin and Settings. Each one opens its own place rather than the
  app's front door - Search opens with the field focused and the keyboard up - and the app
  opens on the folders screen if nothing has been granted yet, because there is nothing
  else it can honestly show. A shortcut for a folder is not offered: a folder is a choice
  the app cannot make for him.
- A saved server can name the folder it opens on: a "Folder to open" field in its editor, kept
  with the connection, so a server is one tap away from the folder he actually uses. Left
  empty it opens the top folder; a saved folder that has gone opens the top folder and says so
  rather than showing a screen that cannot read anything.
- A server that does not answer ends in a plain sentence rather than a screen that never
  changes: opening, listing and reading all give up on their own, a close never makes the
  screen wait on a socket, and a call that was cancelled stays cancelled instead of being
  reported as a broken server.
- Carrying files to a server, from the phone: the side sheet's "Copy to a server" lists
  the servers the app can sign in to, and the picked files (or everything showing) go to
  the top folder on the chosen server, with the same progress and history entry as any
  other copy. A server whose password or key was never saved is not offered, so the list
  never holds a row that cannot work. The other direction was already there, as "Save to
  Downloads" and "Save to a folder on the phone" on a server's own screen.
- Tabs: more than one folder open at once, up to five, with a strip above the list to switch
  and close. A tab remembers the folder and the trail above it, every way of moving keeps the
  active tab in step, and the last tab cannot be closed. The strip appears only when there is
  more than one. Two folders can share a name, so when they do the tab says the folder above it
  as well ("Photos (DCIM)"), because the tab is the only thing saying where a switch goes.
- Two folders side by side on a wide screen, from a small tablet up: the browser splits into
  two panes, each on its own folder with its own tabs and its own place in the trail, and the
  side sheet of either one offers "Copy to <the other one's folder>" for the picked files (or
  everything showing). The copy is the same carry as everywhere else, so it shows the same
  progress, lands in the same history and settles a taken name the same way. On a phone, or
  with the screen too narrow to hold two, the browser stays one pane, exactly as before.
- Extracting a password-protected archive, ZIP and 7z both: the app asks for the password
  when the archive needs one, uses it once and does not save it, and a wrong password is
  reported as a wrong password rather than as a damaged file. Both kinds of encrypted ZIP
  entry are read (the old ZipCrypto one and the AES one), through zip4j: Apache License 2.0,
  208 KB, added for exactly this and nothing else.
- Making an archive with a password on it, ZIP and 7z both. Choosing the type is followed by
  one question: the password, empty by default, because an archive without one is what most
  of them are. A ZIP is written AES-256 through the same library that reads it, and a 7z is
  written with the password in its header, so both open in the app with that password and in
  any other tool that reads AES ZIPs or protected 7z. A plain archive still goes through the
  platform's own writer, because nothing about it changed. The password is used for that
  archive and is not kept anywhere.
- A protected ZIP is recognised before anything is taken out of it: its entries' headers say
  they are encrypted, so the app asks for the password instead of trying, failing, saying the
  archive could not be opened and then asking. A 7z keeps that in its header block, which the
  reader reports as "needs a password", and the ask is the same. A ZIP with only some entries
  protected is still caught, by the reader's own answer when it reaches the protected one.
- A rule's deletes are in the history like anything else. One the bin took says "moved to the
  bin" and its entry offers to put the files back, into the folder each came from. A file a
  rule wanted deleted writes no history entry at all, because nothing happened to it: it is
  waiting in the queue, and the queue is where he answers. An entry written before the
  history kept the bin's id is not offered as restorable.
- An automatic index group is rebuilt by a clock as well as when the app opens: the app
  asks WorkManager to check every six hours, and each group's own interval decides whether
  anything happens. Android decides when that check really runs, so a group set to daily is
  "once a day, when the system allows", and a group set to "when the app opens" is left to
  the app opening. A rebuild the clock starts counts as a scan the app began, so a rule
  waiting for "after a scan" runs after it.
- Copying, moving and deleting ask first and list every file with what will happen to it:
  a name that is already there is made free with a number and the line says so, a folder
  that is deleted goes with everything inside it, and a list longer than twelve is cut with
  a count instead of a scroll that hides the end. The answer comes from the same facts the
  operation uses, so the dry run cannot disagree with what then happens.
- A rule can be told to stop, touching nothing, when more files match than a number he
  sets. It is checked once, before the first action, and the run is written down as needing
  a look rather than as an ordinary success: a rule that runs on its own has nobody to ask,
  and a count far above what he expected is the sign of a rule about to touch the wrong
  thing. Zero, the default, never stops.
- An action can rebuild an index group: the group is chosen from the groups that exist,
  and it is rebuilt once, after the files are handled, so a run does not read the same
  folders once per file. It is the opposite direction to the "after a scan" trigger - a
  rebuild an automation asks for runs no rule, which is what stops a rule with that trigger
  and this action from setting itself off in a loop. It is not free: the group's folders are
  walked in full, and the action says so before it is added.
- A condition can also be the file's contents: one SHA-256 hash, so a rule can act on
  exactly the files that hold the bytes he named, which is how copies of one file are
  picked out of a folder. Reading a file is the costly part, so the hash is worked out
  only for the files the rest of the rule already lets through: the cheap conditions
  filter first, and the contents decide only for what is left. A file the app could not
  read has no hash and never matches a contents condition, rather than being guessed at.
- A hash and a folder path are picked, not typed. The contents condition has "Pick a file",
  which opens the phone's own file chooser and fills in the SHA-256 of the file chosen,
  worked out in the background so the screen does not wait; a hash he was given can still
  be pasted in. The folder condition has "Pick", the same folder walk the rule's own
  folders use. A picked file that cannot be read says so instead of leaving the field
  quietly empty.
- A rule set to run when a folder changes is watched by a foreground service, with
  one quiet notification naming what is being watched: low importance, no sound,
  no vibration. The watching uses the platform's own change events (inotify through
  FileObserver), not polling, so an idle watch costs an open descriptor per folder
  and nothing else. A burst of events is acted on once, after a moment of quiet.
  The service runs only while an enabled rule needs it and stops when none does.
  What it cannot do, said here and in Settings: a force-stop stops it until the app
  is opened again, Android can kill it when memory is short, and a folder reached
  only through the single-folder picker cannot be watched at all.
- A rule can also run on its own clock: every so many hours, or once at a time he
  picks. Both are WorkManager work, so Android decides when they really happen. The
  interval is never shorter than fifteen minutes, the pass only runs when the
  battery is not low, and a one-off time can wake later than the time he set. That
  is said on the field itself, not only here. A rule that is switched off has its
  work cancelled, so nothing fires for a rule that no longer asks for it.
- A rule can run while the phone is charging. That is WorkManager work with a charging
  constraint, asked for once an hour: Android decides when it really runs, it may hold it
  for a maintenance window, it never runs on battery, and a phone that is never charged
  never runs it. All of that is on the field itself, not only here.
- A rule can run when storage runs low, with the number of gigabytes he sets. Android stopped
  telling apps that storage is low, so the app asks the system for free space on its own clock
  - at most every fifteen minutes, and it can be later - and the rule runs only when the
  storage its folders sit on really is under the number. A folder that cannot be read counts
  as low rather than as fine.
- A rule can run when its folders hold more than a number of files he sets. Every file counts,
  not only the ones the rule would match, and the count is taken on the app's own clock, at
  most every fifteen minutes. The walk stops as soon as it knows the number is passed, so a
  folder of a hundred thousand files answers as quickly as one of ten.
- A rule can run when an index scan finishes. The scan is the app's own walk of a folder
  tree, so the rule runs at the moment the rows are written, through the same one-run-at-a-time
  gate as everything else. A scan that finishes while the app is closed runs nothing, and the
  next scan that finishes is the one that runs the rule; a scan that stopped at its own limit
  counts as finished.
- The summary can also be written by itself: a switch in the automations section, a folder he
  picks, and every day or every week. It is the same text, written into that folder as
  `catfe-summary-<date>.txt` with a notification saying it was written. Nothing is sent
  anywhere and no server is involved. Android decides when the work really runs, so a daily
  summary can arrive a day late, and a summary written twice in a day replaces itself rather
  than filling the folder with copies of the same numbers.
- The totals can be shared: "Share the summary" on the runs screen hands the same text a
  scheduled report writes to whatever he picks. It says each rule's runs, what it did, the
  average run, and the refusal seen most often; a rule that never refused says nothing about
  refusals, and an empty list says nothing has run yet rather than showing nothing.
- Behind the watch there is a periodic reconciliation pass through WorkManager, for
  a change the watch missed: the app was force-stopped, the service was killed, or
  a folder was added after the watch started. Fifteen minutes is the shortest
  interval Android allows, the pass only runs when the battery is not low, and the
  system decides when it actually happens, so it can be much later than that. The
  pass is cancelled when no rule needs it, so nothing wakes the phone for nothing.
- A tile in the grid carries the same two facts a row does: the file's size and the day
  it was last written, on two lines under the name so the date is never cut off. A folder
  shows the day alone, since its size is not what he is looking at.
- Pictures and videos show the picture itself in the list and in the grid, not a
  generic icon: the image scaled down, or one frame of the video. Low resolution
  on purpose, since the row is small, and decoded off the main thread so the list
  keeps moving. A file whose picture cannot be read keeps its icon rather than an
  empty box, and a row that scrolls away stops asking for its picture.
- Tools, from the hammer in the top bar, all working on the current folder and
  everything under it: SHA-256 for the selection (or every file here when
  nothing is selected), a scan for folders with nothing in them (which can then
  be deleted through the normal confirmation), the biggest files, and files that
  hold the same bytes. Duplicates are found by size first and only hashed when
  two files share a size, so a folder is not read twice over for nothing; the
  answer also says how much space the copies take. Space shows what each folder
  here takes, largest first, with a total for the whole folder. A folder's figure
  includes everything inside it however deep, and files sitting in the folder
  itself count towards the total without belonging to any of the folders.
- Which lines the side sheet offers is a choice, in Settings under Side sheet, the same shape
  as the tools' own choice: each of the eight everyday lines (bin, index groups, uploading from
  the phone, saving to Downloads or to a phone folder, hidden files, copying to a server,
  automations) can be switched off and comes back the same way. The way to settings, the storage
  roots and the permission prompts are not on the list: losing those is losing the way out.
- The side sheet's own labels come from the language files like every other
  label: the way to a folder by path, the bin, the storage roots, index groups,
  uploading from the phone and saving to it, showing or hiding hidden files,
  copying to a folder or to a server, automations, settings and the all-files
  permission are written in English, Arabic and German, and a test fails if one of
  them is left in English in the other two. The favourite folders keep the names
  the file system gives them, since those are the folders' names.
- The Tools page is a list down the screen, one tool per line: its name, one line
  saying what it does, and a chevron, so a tool is read before it is run instead
  of guessed at from a row of buttons. A tool he never uses can be switched off in
  Settings, and it then does not appear on the page at all. The last tool left
  cannot be switched off, since a Tools page with nothing on it is not a tool
  page.
- Every scan is bounded and says when it stopped early, so a folder with
  thousands of entries cannot hang the app.
- The tool results are worded by the screen, in the language that is on, and
  every count goes through the language's own plural rules: a folder holding one
  file reads as one file, not "1 files", a set of copies reads as one copy or
  three copies, a scan that looked at one entry says one entry, and one empty
  folder found is one empty folder. Arabic gets its full set of forms, since it counts one, two, a
  few and many differently. The line above a tool's result names the folder it
  was run on, with internal storage called what the language calls it rather
  than the English name the system gives it, and the trail under each empty
  folder row is built the same way: the folders between where the scan started
  and the row, with that same name at the front. The trail is stored as the
  pieces it is made of, so it still reads from where the scan began after he has
  walked somewhere else.

**Archives**

- Compress the current selection. When more than one type is switched on in
  Settings the app asks which to use, and it makes a ZIP or a 7z; when only one is
  on it does not ask, it just uses that one.
- Extract a ZIP into a new folder next to it, all entries or the ones you
  select.
- Write a 7z archive as well as read one, in LZMA2. 7z keeps its index at the end
  and seeks back to fill it in, so it is built in a temporary file and copied to
  the destination at the end, which costs the archive's size in free space while
  it is being made. The Create action still only offers ZIP: which type to use is
  a question that belongs in the interface, and that comes with its settings.
- Extract a 7z archive the same way, through Apache Commons Compress with the
  LZMA coder it needs. 7z keeps its index at the end of the file, so it is
  opened through a temporary copy of the archive that is deleted afterwards;
  that copy needs as much free space as the archive itself.
- A move and a rename do not copy anything into the bin: they leave a note saying
  where the file went, because it is still on the device and a copy would cost its
  size twice. A restore copies it back from where it is now. When the file has
  moved again or gone, the row says so instead of offering a restore that cannot
  work. A rename makes such a note, and so does a cut that is pasted, each when
  its switch in Settings is on; the note keeps the folder the file came from, so
  a restore puts it back there rather than in the folder it was moved into.
- An Archives section in Settings: each type with a switch. A type switched off
  never appears in the Compress question, and the last one cannot be switched off.
  When two files he picked would share one name inside the archive, he is asked
  before anything is written: rename them to a name he types, overwrite so the
  later one sits on top of the earlier one, or add a number so the later one
  becomes "notes (1).txt". The first of the two keeps its name. If another clash
  is left after that answer, he is asked again rather than having a rule chosen for
  him, and cancelling leaves the archive unmade.
  One of those three can be made the default there: Ask me, Overwrite or Add a
  number. "Ask me" is what it is until he chooses. Renaming cannot be a default,
  because the new name has to come from him, so choosing it still asks.
  Two more choices live there: when compressing, whether the files go inside a
  folder named after the archive or are compressed as they are; and when
  extracting, whether the contents come out inside a folder named after the archive
  or straight into the folder being browsed. Both default to the folder, because
  that is what makes an archive open as one tidy folder.
- The bin introduces itself the first time he opens it while it is off: the screen
  dims, a light with an arrow comes up over the bin, and a card says what the bin
  would do for him and offers to turn it on. It is shown once and never comes back,
  whether he takes the offer or not. Afterwards the bin still says plainly that it
  is off, as a line, because that is the truth.
- An icon can be added from Settings, not only changed once something else had set one:
  type the extension, pick the icon, and the row appears in the list beside the others.
- Settings has a Bin section: one switch for whether deletes are kept at all, the
  period as chips (1, 3, 7, 14 or 30 days, or until it is emptied), and the two
  cases he named as their own switches, a move and a rename, each explaining that
  the bin keeps a note rather than a copy. It also says in one line that already
  compressed kinds are stored as they are.
- The bin has its own place, opened from the side sheet: a screen rather than a
  dialog, so the folder behind it does not move, with the way back in the corner
  every other screen uses. Each row says what the item is, whether it is held or
  only noted, and whether it can come back: a note whose file has moved again or
  gone says so and shows no restore button. Emptying the bin is one press, and it
  says how many went.
- A delete with the bin on copies the file into the bin and then removes it from the
  folder it was in, so the file is gone from where it was and still in the bin to give
  back; with the bin off it is deleted outright. A permanent delete from the bin takes
  the copy off the device as well, so nothing is left behind at the old path. When the
  copy cannot be made, the file stays where it is and the message says so instead of
  the file being lost.
- The recycle bin is off until it is turned on. The rules, the keeper, the index,
  the storage, its own screen and its Settings section all exist and are tested,
  and a delete goes through them, but the switch starts off, which is what he
  asked for. So instead of switching itself on, the app says once, the first time
  a folder is open, that the bin exists and offers to turn it on; the answer is
  remembered either way, so it never asks twice. A folder is held as one archive
  of its contents, so deleting a folder is recoverable in the same way a file is,
  and a restore unpacks it into a new folder of the same name.
- A folder is hidden from the side sheet: "Hide this folder" asks for a name, a passphrase
  twice and how it should open, and says in red, before anything moves, that the files go
  into the app's own storage, that nothing is encrypted, and that uninstalling Catfe deletes
  them with it.
- A hidden folder opens the way he chose when he hid it, and only that way: a scroll to the
  very top, a scroll to the very bottom, or a double tap on the one file he named. The other
  gestures do nothing. The gesture is made in the folder the hidden one was in, which is the
  folder still on the device, since the hidden folder itself is gone from it. Each child
  records the gesture that opens it, so one folder holds several: one on a scroll to the top,
  one on a scroll to the bottom, and the rest on a file in that folder that he names when he
  hides them. A second child on a gesture already taken there is refused, because it would
  put the first one out of reach; the question offers only that folder's own files for a
  double tap, and says so when it has none. The passphrase question says plainly when the phrase is wrong and
  stays open so he can try again, and the right one opens the folder where it lives: the
  files stay inside the app and nothing goes back on the device.
- A hidden folder he has opened is a screen of its own: its folders and files, a way into
  each folder and back up, and a line saying that the files are inside the app and other
  apps cannot see them. The way out is a button on that screen, "Put it back", which asks
  which files he means and writes only those back to the folder they came from, leaving
  everything else hidden; the screen says how many files went back, or that none could be
  written. Walking out with Back leaves the folder hidden and puts nothing back.
- The hidden folders are listed in Settings under their own section, "Hidden folders": what each one is
  called, how many files it holds and the path it came from, with Take it out and Forget it
  on each row, and a line at the top saying plainly that the files live in the app's own
  storage, that nothing is encrypted, and that uninstalling the app takes them with it.
- A secret folder is a folder whose contents are moved into the app's own storage: the path
  he chose is left with nothing in it, and the files are inside Catfe, opened by the
  passphrase he set and browsed there, and put back out again either by choosing files on
  that screen or by Take it out in Settings. It is called a secret folder and
  never a secure one, because nothing is encrypted: another app cannot see the files, but
  they are as readable as the app's own data, and uninstalling the app takes them with it.
  That is said plainly where one is made, in red, in the language that is on.
- A compressed file opens as a place he can walk: the preview shows the folders inside it
  first and its files under them, a folder opens the way a folder in the list opens, there
  is a way up, and the trail above the rows says where inside the archive he is. Nothing is
  unpacked by looking, and an Extract button unpacks the whole archive from the same place.
  It used to be one flat list of every path inside the file, which is not how a folder reads.
- Extraction picks the method from the file's extension and does not ask first.
  Only when that fails does the app offer the other method to try, so a file that
  was misnamed still opens.
- Archive entry paths are checked before anything is written, so an archive
  cannot drop files outside the destination, and extraction stops at entry
  count, per-entry size and total size limits. Both formats go through the same
  checks.

**Appearance**

- The launcher icon is the cat over the folder: an adaptive icon, so the
  launcher shapes it to its own mask. The brown behind the cat is its own
  background layer, the cat and the folder are the foreground layer inside the
  safe zone, and the black surround the artwork came with is gone. There is a
  separate round icon for launchers that ask for one, and the usual set of
  densities for launchers that do not use adaptive icons.
- Every tappable control is at least 48dp across, the size Android asks for: the
  round search button draws its circle at 40dp inside a 48dp target, and the
  colour swatches are a 48dp touch area around a 40dp circle.
- Settings, opened from the side sheet, is a short list of sections rather than
  one long page of controls: File icons, Themes, Tools and The file menu. Each line
  opens the section it names, and back goes up one level, so a setting is two
  taps away and the screen never has to be read from top to bottom to find it.
- Themes holds the mode (follow the device, light or dark; the three choices wrap
  onto a second line rather than losing one off the edge at a large text size), the accent colour
  (six presets or your own from red, green and blue sliders, each slider sized to
  the row so its top end is not past the edge of the screen), the text colour, the
  letters, the surface behind the list, the background picture and the
  transparency of the panels. Every choice is remembered.
- The file menu's colours live in one place: inside the theme editor, not as a row of
  their own in the Settings list, so the same setting is not offered twice.
- The Settings screen can wear colours of its own: the theme editor has a Settings
  screen section with a surface colour and a text colour, kept apart from the rest of
  the app, and the descriptions on that page are mixed from the text colour he chose so
  they stay readable on his surface instead of keeping the app's own dim tone.
- A theme section compares itself with what he has: "Old" and "New" put the real
  page in front of him, and a line above the sample says which of the two he is looking
  at. Holding one shows that version for as long as his finger is down and letting go
  after a real hold puts his own change back, which is how two colours are compared; a
  quick tap pins the one he tapped, so it stays while he looks around the screen, and a
  button beside them opens that same version on a screen of its own, with the section's
  sample alone on it. The editors below always change his own version, whatever is on
  screen, so looking at the saved theme never costs him work done in another section.
- Themes opens the theme editor rather than spreading the controls through the
  section, with the mode still at hand because it is the change made most. The editor
  is a short list of the four things a theme is made of, and each line opens an editor
  holding only that one thing. That editor opens inside Settings, not over it: back
  goes to the editor's list, and back again to Settings.
- Themes he keeps by name are on the Themes page itself, not only inside the editor: a
  tap on one opens the editor already wearing it, and the bin beside it forgets it. The
  same list sits at the top of the editor, where Keep is, because that is where a draft
  exists to be kept. He kept a theme, came back out, and found no sign of it - the list
  lived only inside the editor, so keeping one looked like saving a name and nothing else.
- Leaving the theme editor with unsaved changes asks on every way out, not only the back
  arrow: the system back gesture is caught too, and leaving a part keeps what he changed in
  that part rather than reverting it in silence (Cancel is how a part is thrown away). It
  used to warn on the arrow alone, which is a warning he learns to trust and then loses an
  edit to. A process killed while the editor is open still loses the draft: nothing is
  written until Save.
- Nothing an editor does reaches the app until Save. He edits a copy, so a colour he
  does not like is left behind by Cancel, and cancelling one section keeps what he had
  already done in the others. Leaving the editor with unsaved changes asks whether to
  save them first, with a plain yes or no, and leaving without saving puts the old
  theme back.
- At the top of each section's editor is one button that switches the whole app
  between the old theme and the new one, so a change is looked at where it will be
  used rather than in a sample box, and the app goes back to the saved theme when the
  editor is left.
- The text colour is the one choice that can make an app unreadable, so it is
  never used as it is: it is checked against the background and moved towards
  black or white until it passes the contrast rule. A pale pick on a pale
  background still reads, and the test suite holds every preset to that.
- The letters can be the app's own, sans, serif or monospace. Only the family
  changes, so no size or weight moves and nothing stops fitting.
- Transparency sets how far the panels let a background picture through, from
  half see-through to solid. It only has an effect while a picture is set.
- Icons for a whole kind of file are listed in Settings, with the icon in use,
  a Change button and a way to remove it, so a kind does not have to be found as
  a file first. One file's own icon still wins over its kind.
- The accent is checked for contrast, so a very pale or very dark pick is nudged
  until text on it and the accent itself stay readable instead of being refused.
- The colours a fresh install starts with are the launcher icon's own, not a
  guess at them: the icon's edge brown is the accent, the folder's peach is the
  surface behind the list, the cat's fur is the page in light mode, and the ink
  and the dark page are that same brown mixed down. Every default pair is held to
  the contrast rule by the tests, so the app looks like its icon out of the box
  and stays readable. The dialog and sheet containers are part of the palette too,
  not only the page: without them every dialog would keep Material's own
  grey-violet and the app would stop looking like one thing.
- The Space tool draws its answer as well as listing it: a treemap of this
  folder's folders, each block's area being its share of the space, so the folder
  that is most of the size is obvious before any number is read. Blocks are laid
  out by the squarified method, which keeps them close to square instead of
  leaving slivers, and only a block with room for a name gets one. The layout is
  plain arithmetic in the model module with tests of its own: every block is
  proportional to its weight, the blocks fill the box, and no two overlap. After a full
  scan a block is also a way in: pressing one opens the same distribution screen for that
  folder, as if he had entered it and measured it, and what is inside grows out of the
  picture rather than sliding in from the side, because the block he pressed is what
  opened. After "In this folder" the blocks are a picture and nothing else, because that
  measurement is one level and a press took him somewhere he did not ask to go. The list
  under the map opens folders either way.
- The surface behind the list can be tinted on its own, apart from the picture
  behind the whole app: six presets or your own colour from red, green and blue
  sliders, or none to leave the list on the theme's own surface. The colour is
  mixed into the theme background rather than painted as it is, so the list is a
  wash of it and the text on the list keeps the contrast it has in the plain
  theme, in light and dark alike.
- The chosen picture is copied into the app's own storage. The address the
  system picker hands out is only readable while the screen that asked for it is
  alive, which is why a chosen picture used to disappear the moment the app was
  left and reopened. A copy in private storage needs no permission and cannot be
  revoked, moved or deleted from outside the app. A file that is not a picture
  is refused with a sentence in the dialog instead of becoming a background that
  silently draws nothing, and the dialog comes back with its picker intact if
  Android rebuilds the screen while the picker is open.
- A background picture, chosen with the system picker. It sits behind the
  interface with a dimming control: at 0 the picture is untouched, at 1 it is
  covered, and the slider is that scale, not a number that only moves the
  picture between two shades of invisible. One layer does the dimming, and the
  screen above it leaves its own background out while a picture is set, so the
  picture is dimmed once instead of twice. The panels above it stay slightly
  see-through so the picture reads through them. This is a picture inside the
  app, not a transparent window onto other apps.
- The background picture section in Settings shows a thumbnail of the picture in
  use, so a choice that cannot be read any more shows as a marked box in the
  place the choice was made instead of as an app that quietly looks the same as
  before.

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

```sh
./gradlew test           # unit tests
./gradlew assembleDebug  # debug APK in app/build/outputs/apk/debug/
```

The debug APK is signed with the app's own key when `keystore.properties` is
present, and with the standard debug key when it is not.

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
| `core:archive` | ZIP and 7z reading and extraction, ZIP creation, with path and size safety limits. |
| `core:bin` | The recycle bin's rules and the keeper that writes an item in, gives it back and sweeps out what is past its period. |
| `core:secret` | A hidden folder: the folder he hid, its passphrase kept as a salted hash and never as a phrase, its files kept in the app's own storage, and the reveal that writes them back where they came from. It encrypts nothing, which is why the app calls it hidden and never secure. |
| `core:automation` | Automation rules without a screen: the rule and its condition blocks, the eight triggers (run by hand, a time once, every so many hours, when a folder changes, while charging, when storage is low, when a folder holds more than a number of files, when an index scan finishes), the matching, the bin and permanent-delete conditions, the copy guard that stops a copy rule feeding itself, the copy-once memory, the open action list each action declares its own fields and checks for, the bounded walk over a rule's folders, and the checks that keep an unusable rule from being saved. |
| `core:index` | The search indexes: what an entry is, what a group covers, how a query matches, when a group is due to rebuild, the rules for naming a group, how a smart scan orders the groups and counts what it found, and the rule that a hit is checked again before it is opened. |
| `core:storage-android` | Storage Access Framework provider and the saved folder grants. |
| `core:storage-filesystem` | Direct filesystem provider for All files access, storage roots and the permission check. |
| `feature:browser` | The Compose browser screen, its view model and its dialogs. |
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
That is 938 test methods today, counted in the source, and every run says how many cases it actually ran.

The Android-side providers and the Compose screens have no automated tests
yet; they are checked by hand on a device. Size is measured rather than assumed:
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
- TAR, RAR and the other archive formats: ZIP and 7z are the two the app makes
  and reads.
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
- `extras/plugins/<name>/` is one extra: a `README.md` and, when it exists, its code. An extra
  that is not built yet still gets its folder with `Coming soon` on the first line, so the
  arrangement is visible before the work is.
- `settings.gradle.kts` includes the `:extras` module only when the folder is here, and the app
  takes it as a dependency only when the module is here.
- The app reaches it through one reflective call in
  `app/src/main/kotlin/com/engemaa/fileflow/app/extras/Extras.kt`: a direct reference would stop
  the simple edition's build dead, and the point is that deleting the folder is a complete way to
  build the simple edition. When the folder is gone the list is empty, and the Extras section in
  settings says so rather than looking broken.
- The Extras section lists what this build carries and marks a placeholder `Coming soon`.

The first extra is `extras/plugins/coming-soon/`, a placeholder, so the arrangement is visible in
a real build rather than only described here.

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
3. the APK uploaded as the `catfe-debug-apk` artifact on the run page.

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

## App identity

The application id and the visible app name live in `gradle.properties`
(`fileflow.appId`, `fileflow.appName`). Changing either is a one-line change
in one file. The Kotlin package names are still `com.engemaa.fileflow`, which
is invisible to the device.
