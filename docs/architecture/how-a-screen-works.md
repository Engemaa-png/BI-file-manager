# How a screen works, from the tap to the pixels

The browser is the only screen in `feature:browser`, and everything in that module follows the
same three pieces:

```
  BrowserScreen(state, actions)      draws. A pure function of the state.
          │  a tap calls actions.delete(files)
          ▼
  BrowserActions                     a bag of lambdas. No view model, no Android.
          │
          ▼
  BrowserViewModel                   owns the state. Calls the engine and the ports.
          │  updates StateFlow<BrowserUiState>
          ▼
  BrowserScreen                      redraws with the new state.
```

`app/BrowserHost` is what puts those three together: it creates the view model with its ports,
wraps it in `BrowserActions`, collects the state, and draws `BrowserScreen`.

## One tap, followed all the way

Deleting two files, as an example.

1. **The list.** `FileList`/`FileGrid` draw rows from `state.items`. The selection row's delete
   button calls `actions.delete(selected)`.
2. **The actions.** `BrowserActions.delete` is a lambda wired in `app/BrowserHost`
   (`rememberBrowserActions(viewModel)`) to `viewModel.delete(files)`. Nothing else happens in
   the screen.
3. **The view model.** `BrowserViewModel.delete` asks the engine in `core:operations` to delete
   them. The engine walks the provider, reports per file what happened, and the bin in
   `core:bin` decides whether the file is kept. The view model never touches a `File`.
4. **The state.** The result comes back as facts. The view model puts them in the state - the
   items are re-read, a line for the message bar is set, and the screen is told to redraw. A
   message that needs words is worded from a resource, never built in English here.
5. **The screen.** `BrowserScreen` draws the new list, the message bar and the undo action. The
   message itself lives in `state.message`; the screen does not ask what happened.

Anything that is not a redraw leaves the same way: the view model emits a `BrowserEvent`
(`OpenFile`, `ShareFiles`, `CopyPath`, `CopyText`) on `viewModel.events`, and `app/BrowserHost`
collects it and does the Android thing - start an intent, put text on the clipboard, share a
`content://` URI.

## Why it is split this way

- **The screen has no reference to the view model.** That is what lets `ScreenShotsTest` draw a
  screen from a hand-made `BrowserUiState` with no storage, no permissions and no device.
- **The view model has no `Context`.** Everything Android is behind a port, so the state
  machine can be tested on the JVM.
- **Facts, not sentences.** `core` hands back what happened (kind, count, names, destination);
  the screen words it with a plural resource. A sentence built in `core` would be English on
  every screen, which is exactly the bug the language sweep was for.

## The ports

The view model takes interfaces, and `app` supplies the implementations. The interface is
declared in `feature:browser`; the store that writes to the device is in `app`.

| Port | What it answers | Implementation in `app` |
| --- | --- | --- |
| `StorageProvider` | lists a folder, opens a file, makes and deletes | `FileSystemStorageProvider`, `SafStorageProvider`, `SftpStorageProvider` |
| `ArchiveBridge` | makes and opens archives | `ProviderArchiveBridge` |
| `BinBridge` | keeps a deleted file, puts it back | `ProviderBinBridge` |
| `SortRepository`, `ViewModeRepository`, `HiddenFilesRepository`, `LastFolderRepository` | one remembered choice each | `SortStore`, `ViewModeStore`, `HiddenFilesStore`, `LastFolderStore` |
| `FavouritesRepository`, `AutoFavouriteRepository` | the pinned places | `FavouritesStore`, `AutoFavourites` |
| `IconRepository`, `TagRepository`, `CollectionRepository` | what he has attached to files | `IconStore`, `TagStore`, `CollectionStore` |
| `OperationHistoryRepository`, `HistorySettingsRepository` | the history page and its filters | `OperationHistoryStore`, `HistorySettings` |
| `Journal`, `OperationJournal` | operations that have to survive the app closing | `JournalStore` |
| `WatchedFilesRepository` | the files he asked the app to check each time a place opens | `WatchedFileStore` |
| `IndexBridge` | search over the built index | `SearchIndexBridge`, `SearchIndexStore` |
| `ListingCache` | the last reading of each folder | `PreferencesListingCache` |
| `ShareUriSource` | a `content://` URI for a file | `BrowserHost`'s own file provider |

A port that is null is simply off: the view model has every one of them optional, so a test can
build it with only what that test needs.

## The rules this screen keeps

- A dialog is part of the screen, not a separate route. It is drawn from a field in the state
  (`state.properties`, `state.iconTarget`, a local `remember` for the rest) and closes by
  clearing it.
- Back is handled in one place, `BrowserScreen`, in this order: close the sheet, leave
  selection, end a search, then go up a folder.
- One message bar. Anything the user must read goes through `state.message`; anything that must
  happen outside the app goes through `BrowserEvent`.
- A long operation shows progress in the state, and can be cancelled through
  `actions.cancelOperation`.
