# Extras

Everything that is not the app itself lives in this one folder, so the two editions are the same
code with this folder taken away.

- **The full edition** is the repository as it is: the app and everything under `extras/`.
- **The simple edition** is the same code with this folder deleted. Nothing in the app refers to
  it by name, so the build works either way, and the app simply has no extras to show.

Inside, each extra has its own folder under `plugins/`, so somebody who wants only some of them
takes those folders and somebody who wants none deletes this one. An extra that is not built yet
still gets its folder, with "Coming soon" written in it, so the arrangement is visible before the
work is.

## Adding an extra

1. A folder under `plugins/`, named for the extra, with a `README.md` saying what it does. If it
   is not built yet, the first line of that file is `Coming soon`.
2. Its code in `src/main/kotlin`, and its entry in `PluginList` so the app can show it.
3. Nothing else: `settings.gradle.kts` includes this module only when the folder is here, and the
   app reaches it through one small seam (`app/src/main/kotlin/com/engemaa/fileflow/app/extras/`).

The simple edition is built by `.github/workflows/simple-edition.yml`, which deletes this folder
before it builds. That is why the job exists rather than a separate repository: the two editions
are one code base, and the difference is a deletion the workflow makes every time, checked before
it builds (the build fails if the extras module is somehow still there).

The app must build with this folder gone. That is the whole test of whether an extra was added
cleanly: delete `extras/`, build, and the app still works with no extras listed.
