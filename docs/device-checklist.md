# Device checklist

What to press, in what order, to prove the paths that a build and a test cannot prove.
Every item says what should happen, so a wrong result is visible rather than judged.

Nothing here is destructive if followed in order: the first items use a folder you make for
the purpose. Do them in the order written, because later ones assume the earlier ones passed.

## 0. Before anything

1. Install the APK over the last one. It should install without uninstalling, and the
   version at the bottom of Settings should be the one in the release notes.
2. Make a folder for testing: `Download/catfe-test`, and put five files in it (any files,
   for example copies of two photos and three text files).

## 1. SFTP: does a server dial at all

This is the one that a build cannot prove, and the one that failed silently in 0.1.139
because the app had no network permission.

1. Settings, SFTP, add a connection: a server you know, with its port, user and password.
2. Save, then press connect.
3. Expected: it either connects and lists the server's folder, or it fails with a sentence
   about the server, the address or the password. A failure that says "permission" or
   "EPERM" means the app still cannot use the network, and that is a bug: send it back.
4. Put the phone in flight mode and press connect again. Expected: a plain "no network"
   message, not a crash and not a hang.

## 2. A run that moves, and a run that deletes

1. Settings, Automations, New automation. Name it `test move`. Folder: `Download/catfe-test`.
   Condition: type is `txt`. Action: move into `Download/catfe-test/moved`.
2. Save, then "Show what it would match". Expected: it lists the three text files and says
   nothing was changed.
3. Press Run. Expected: three files in `moved`, a run record with three changes, and the
   notification (if the rule has one) counting three.
4. Open the run in "What the rules did". Expected: each file with what happened to it.

Now the delete:

5. Duplicate the rule. In the copy, replace the move with "delete for good", and make it
   copy to `Download/catfe-test/backup` first.
6. Run it on a file you do not mind losing. Expected: the copy is in `backup`, the original
   is gone, and the run says both.
7. The copy-before-delete guard cannot be staged by hand, because it happens inside one
   run: the tests cover a damaged copy. What to check on the phone is the order in the run
   record: the copy is listed first and says where it went, and the delete comes after it.
   If a delete ever appears without a copy before it on a rule that has both, send the run
   record back.

## 3. A rule from the templates repository

1. Settings, Automations, "Connect a GitHub repository". Enter `Engemaa-png/BI-file-manager`
   (or its address). Press Look.
2. Expected: three templates, each with a category, a version and a file, and no red lines.
3. Press "Look at it" on "Old APKs". Expected: a line saying what the rule would do, and
   the note that importing opens it in the builder switched off.
4. Press "Import as a draft". Expected: the builder opens with the rule switched off.
5. Try to switch it on and save. Expected: it refuses with "Run a dry run of this rule
   before switching it on". Press "Show what it would match", then save again: now it saves.
6. Look at the repository again. Expected: "Old APKs" now says which version you imported
   and when.
7. The screenshots template: import it and expect the builder to say a folder has to be
   chosen. That is deliberate: the template does not guess where your screenshots go.

## 4. Killing the app in the middle of a run

1. Make a rule that moves a few hundred files, so the run takes long enough to interrupt.
2. Start it, then open the recent apps list and swipe the app away.
3. Open the app again and go to "What the rules did".
4. Expected: the run is there, marked as needing a look rather than as a success, with the
   files it did reach. The files it did not reach are still where they were.

## 5. The waiting list, and stopping

1. Start a long run on rule A, then start rule B while A is going.
2. Expected: B waits and says it is waiting rather than running beside A.
3. Press "Stop everything" while A is running.
4. Expected: A stops between files, not in the middle of one, and is recorded as cancelled;
   B does not start.

## 6. The new triggers

These four cannot be proven by a build, because each depends on the phone and on Android's
own scheduling. Give each one a rule that writes a report into a folder, so a run is visible
even when nothing was moved.

1. **While charging.** Make a rule with the "While charging" trigger and a report action.
   Switch it on, save, and leave the phone on the charger for an hour. Expected: at most one
   run in that hour, and none at all while it is off the charger. If it runs on battery, that
   is a bug.
2. **Low storage.** Make a rule with "Low storage" set to a number bigger than the phone's
   free space (for example 500 GB). Expected: it runs within about fifteen minutes, because
   the phone really is under that number. Then set the number to 1 GB on a phone with more
   than that free: it should not run. If it runs either way, the check is not working.
3. **Too many files.** Make a rule with "Too many files" set to 3, watching a folder with
   more than three files. Expected: a run within about fifteen minutes. Point it at an empty
   folder instead: no run.
4. **After a scan.** Make a rule with "After a scan" and a report action, then rebuild an
   index group. Expected: a run appears in "What the rules did" as the index finishes. If the
   app was closed while a scan was running, nothing should appear until the next scan ends.

## 7. The summary on a clock

1. Settings, Automations, "A summary on a clock": pick a folder, choose "Every day", switch
   it on.
2. Expected: within a day, a file named `catfe-summary-<date>.txt` in that folder and a
   notification saying it was written. Android decides when, so it can be later than a day.
3. Press "Share the summary" on the runs screen: the text should read the same as the file.
4. Switch the schedule off, and check no new file appears after a day.

## 8. Anything that looks wrong

Send back: the run's page (it can be shared as text from the run screen), the rule's name,
and what you expected. A run record is worth more than a description of what happened.
