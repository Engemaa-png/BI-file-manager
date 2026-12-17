# Where things live

The repository is eleven Gradle modules, and the folder inside a module follows the package:
`app/src/main/kotlin/com/engemaa/fileflow/app/...` is the `app` module's code, and so on. The
root of the repository is only build files, the README, this `docs` folder and the modules.

```
BI-file-manager/
├── README.md                 what the app does, screen by screen, and what changed
├── docs/                     this folder: the architecture, in words
├── app/                      the Android shell and every store that writes to the device
├── feature/browser/          the browser screen: state, actions, view model, dialogs
└── core/
    ├── model/                plain data and rules, no Android
    ├── storage/              the provider contract
    ├── storage-filesystem/   the provider over java.io.File
    ├── storage-android/      the provider over the Storage Access Framework
    ├── operations/           copy, move, delete, rename, compress, extract
    ├── archive/              zip and 7z
    ├── bin/                  what a deleted file becomes
    ├── index/                the search index
    └── automation/           rules, runs, reports, templates
```

## Inside `core`

Each `core` module is small and flat: its package holds its files, and the file name says what
the file is (`Bin.kt`, `ZipExtractor.kt`, `SortSpec.kt`). Tests sit in the same package under
`src/test`, named after the file they test. A core module never has a `Context` and never has a
screen.

## Inside `feature/browser`

The package `com.engemaa.fileflow.feature.browser`, with five folders inside it: `dialogs/`
for every dialog the browser opens, `list/` for the rows and the things a row draws, `search/`
for the search and the path field, `pages/` for the screens that open over the browser, and
`ports/` for the interfaces the app implements. Read by role:

| Role | Files |
| --- | --- |
| The screen and its state | `BrowserScreen`, `BrowserChrome`, `BrowserState`, `BrowserActions`, `BrowserViewModel`, `BrowserTool`, `TabStrip` |
| The list and one row | `list/` - `FileList`, `FileGrid`, `ItemIcon`, `FileIcons`, `Thumbnails`, `ItemFormatting`, `HiddenFiles`, `SortMenu`, `ManualOrder` |
| Dialogs | `dialogs/` - `Dialogs`, `PreviewDialog`, `PropertiesDialog`, `TagDialog`, `DiffDialog`, `BatchRenameDialog`, `ArchiveConflictDialog`, `ArchiveTypeDialog`, `FolderChooser`, `IconPickerDialog`, `IconChoicePicker`, `CollectionDialogs`, `ToolsDialog` |
| Search and the path field | `search/` - `PathEntry`, `PathSuggestions`, `SearchResults`, `SearchWords`, `SearchScope`, `SearchKindRow` |
| Pages inside the browser | `pages/` - `HistoryScreen`, `HistorySettings`, `BinScreen`, `ToolFullScreen`, `BrowserTool` |
| Ports the app implements | `ports/` - `ArchiveBridge`, `BinBridge`, `IndexBridge`, `Favourites`, `AutoFavourites`, `Tags`, `Collections`, `CollectionExitBar`, `DetailSettings`, `WatchedFiles`, `SheetItem`, `ListingCache`, `OperationHistory`, `ArchiveOptions`, `IncomingArchive` |
| Words for what the data layer reports | `StorageWords` (in `ports/`), `SearchWords` (in `search/`) |
| Planning an operation before it runs | `OperationPlan` (in `ports/`) |

The two biggest files are the view model and the screen. They are big because they own every
decision the browser makes; anything that can be pulled out of them into a named file has been,
which is why a dialog, a row or a plan has its own file.

## Inside `app`

The package `com.engemaa.fileflow.app`, with five folders inside it: `automation/` for the
rules engine and its screens, `data/` for the stores that write to the device, `screens/` for
the pages that are not the browser, `services/` for the work that outlives a screen and the
index on this device, and `sftp/` for the server client. Read by role:

| Role | Files |
| --- | --- |
| Entry and shell | `MainActivity`, `CatfeApplication`, `FileFlowApp`, `FileFlowTheme`, `SystemBars`, `BackgroundImage`, `BackgroundLayer`, `CarryTarget`, `ShortcutTarget` |
| The browser's host | `BrowserHost` - builds the view model, the actions, and handles its events |
| The index on this device | `IndexBuild`, `IndexBuilder`, `IndexGroupRebuild`, `IndexRebuildSchedule`, `IndexWords`, `SearchIndexBridge` |
| Work that outlives the screen | `LongOperationService`, `LongOperationPolicy`, `ProviderArchiveBridge`, `ProviderBinBridge` |
| Backup | `AppBackup` |
| SFTP | `app/sftp/` - the client, its keys, its rules and its errors, the secrets store, and the server screen with its way out |

### `app/screens`

The pages that are not the browser. Each is drawn from state the app shell holds, and none of
them knows about the browser's view model.

| Screen | Files |
| --- | --- |
| The two access screens, for when Android will not let the app in | `AccessScreen`, `RevokedAccessScreen` |
| A crash, and the log it writes | `CrashScreen`, `CrashLog` |
| The index groups, and the words for one | `IndexGroupsScreen`, `IndexGroupsSheet`, `IndexWords` |
| Settings, and the theme editor inside it | `SettingsScreen`, `ThemeEditor` |
| The bin's first-run explanation | `BinIntroOverlay` |
| The question after an interrupted operation | `RecoveryDialog` |

### `app/services`

The work that outlives a screen, and the index on this device.

| Role | Files |
| --- | --- |
| An operation that keeps running | `LongOperationService`, `LongOperationPolicy` |
| The two bridges the browser needs | `ProviderArchiveBridge`, `ProviderBinBridge` |
| Building and keeping the index | `IndexBuild`, `IndexBuilder`, `IndexGroupRebuild`, `IndexRebuildSchedule`, `SearchIndexBridge` |

### `app/data`

The stores. Each one implements an interface declared in `feature:browser`, and each one
writes one thing to the device: a preference, a file in the app's own folder, or both.

| Role | Files |
| --- | --- |
| What the browser remembers | `SortStore`, `ViewModeStore`, `HiddenFilesStore`, `LastFolderStore`, `DetailSettingsStore`, `SheetItemStore`, `ToolVisibilityStore`, `ListingSnapshot`, `PreferencesListingCache` |
| Places and favourites | `FavouritesStore`, `FavouriteEntry`, `AutoFavouriteStore` |
| What he attached to files | `IconStore`, `IconPictureFiles`, `TagStore`, `CollectionStore` |
| The record of what happened | `OperationHistoryStore`, `JournalStore`, `WatchedFileStore` |
| The bin | `BinStore` |
| The index | `SearchIndexStore` |
| Archives, access and onboarding | `ArchiveOptionsStore`, `ArchiveTypeStore`, `AccessHintStore` |
| Manual order | `ManualOrderStore` |

`ThemeStore`, `BackgroundPictureStore` and `LanguageStore` stay in the app package: they hold
the theme, the background picture and the language switch, and each one draws as well as
stores.

### `app/automation`

The rules engine, everything it does on the device, and the screens that show it. It has a
folder of its own because it is a whole feature that the browser only reaches through a
button: nothing in `feature:browser` depends on it.

| Role | Files |
| --- | --- |
| Running a rule | `AutomationRunner`, `AutomationCatalog`, `AutomationPause`, `AutomationReconcile`, `AutomationPreview`, `AutomationTransfer`, `AutomationHashing` |
| Keeping a rule and its runs | `AutomationRuleStore`, `AutomationRunStore`, `AutomationTemplateStore`, `TemplateRepositoryClient` |
| On the device | `AutomationWatchService`, `AutomationNotifications`, `AutomationReportSchedule`, `AutomationIndexScan` |
| Screens | `AutomationsSection`, `AutomationSheet`, `AutomationRunScreens` |
| Words | `AutomationWords` |

A store is the only kind of file that writes to the device, and it implements an interface
declared in `feature/browser`. If a new setting needs remembering, it gets a `*Repository`
there and a `*Store` here.

## Where a new file goes

1. Is it a rule or a piece of data with no Android in it? `core`, in the module that owns that
   subject.
2. Is it drawn on the browser, or does it change what the browser shows? `feature/browser`.
3. Does it need the device - a permission, a notification, a preference, a share, a server
   session? `app`.
4. Does it need the user's words? A resource in the module that draws it, in `values`,
   `values-ar` and `values-de`.
