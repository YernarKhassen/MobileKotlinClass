# Task Manager — HW3 (MVVM · Room · History & Undo)

Continuation of HW1 (console) → HW2 (single screen) → Midterm (4 screens, Navigation Compose).
This version adds **persistent storage with Room**, a strict **MVVM** split
(UI → ViewModel → Repository → Room DAO), and an advanced feature: a persistent **activity log with
Undo, and a Trash with Restore**. All previous functionality (list/search/filter/sort, detail with
status workflow, create/edit form, stats + sync) still works, now backed by the database.

| Tasks | Detail (with history) | Edit (validation) | Stats | History + Undo | Trash |
|---|---|---|---|---|---|
| ![](screenshots/list.png) | ![](screenshots/detail.png) | ![](screenshots/edit.png) | ![](screenshots/stats.png) | ![](screenshots/history_activity.png) | ![](screenshots/history_trash.png) |

## Run

Android Studio Ladybug+ → open folder → Gradle sync (AGP 8.7.3, Kotlin 2.0.21, KSP 2.0.21-1.0.28,
Room 2.6.1, Compose BOM 2024.12.01, Navigation 2.8.5) → run `app` on API 26+.
On first launch the database is seeded with 7 demo tasks; after that everything you do persists.

## Architecture

```
ui/                 Composables + ViewModels (one per screen), UiState data classes
  tasks/ detail/ edit/ stats/ history/   navigation/AppNavigation.kt   components/
data/
  TaskRepository.kt   single source of truth; maps entities ↔ domain; writes log entries in transactions
  local/
    AppDatabase.kt    @Database(entities = [TaskEntity, ActivityEntity], version = 1)
    TaskEntity.kt     table `tasks` (soft delete via deleted_at)
    ActivityEntity.kt table `activity_log` (+ @Embedded "before_" snapshot used by Undo)
    TaskDao.kt / ActivityDao.kt    Flow queries + suspend writes
    Mappers.kt        TaskEntity ↔ Task (Bug/Feature/Chore), TaskStatus ↔ (kind, detail)
model/Task.kt        domain model from HW1: sealed TaskStatus, Task hierarchy, ProjectReport, ActivityEntry
TaskManagerApp.kt    creates the DB + repository once; seeds on first run
ui/AppViewModelProvider.kt   viewModelFactory injecting repository (+ SavedStateHandle)
```

- **UI** never touches data: composables render a `UiState` from `collectAsStateWithLifecycle()` and
  call ViewModel functions (`toggleDone`, `changeStatus`, `save`, `delete`, `undoLast`, `restore`, …).
- **ViewModels** own screen state as a single `StateFlow<UiState>` built with `combine(...).stateIn(...)`;
  writes run in `viewModelScope.launch { repository.xxx() }`. Form state lives in `SavedStateHandle`.
- **Repository** is the only class that knows Room. Every mutation is a `db.withTransaction { }` that
  updates the task *and* appends an `activity_log` row, so the log can never disagree with the data.
- **Room Flows** (`observeActive`, `observeDeleted`, `observeRecent`, `observeLastUndoable`, `observeById`)
  drive every screen, so a change made on one screen (e.g. status on Detail) is visible on
  Tasks, Stats and History instantly — no manual refresh, and it survives process death.

## Requirement checklist

| Requirement | Where |
|---|---|
| LazyColumn with stable keys | `TaskListScreen` `items(state.tasks, key = { it.id })`; `HistoryScreen` `items(key = { it.id })` for both tabs |
| List + detail with Navigation Compose | `AppNavigation.kt`: `tasks`, `stats`, `history` (bottom bar) + `task/{taskId}` + `edit?taskId=` |
| Create/edit form with validation | `EditTaskScreen` / `EditTaskViewModel`: title required & ≤80, description ≤500 with counter, tags charset check, `canSave` gate, `supportingText` errors |
| Delete with confirmation dialog | `TaskDetailScreen` "Move to trash?" dialog; `HistoryScreen` "Delete permanently?" / "Empty trash?" / "Clear history?" |
| Advanced feature | **Activity history + Undo + Trash/Restore** (below) |
| Empty states & feedback | `EmptyState` composable on Tasks (no match / nothing yet), Activity, Trash; Snackbars for done/reopened (with Undo action), undo result, restore, permanent delete |
| ViewModel + StateFlow, `collectAsStateWithLifecycle` | all 5 ViewModels / all screens |
| Separation UI / VM / Repository / data source | packages above |
| State hoisting & reusable composables | `TaskCard`, `PriorityBadge`, `StatusLabel`, `TagRow`, `StatsHeader`, `BarRow`, `SectionTitle`, `InfoRow`, `EmptyState`; screens hoist nav events |
| Room Entity + DAO | `TaskEntity`, `ActivityEntity` / `TaskDao`, `ActivityDao` |
| Complete CRUD | create `add`, read `observe*`, update `update`/`setStatus`, delete `moveToTrash`/`deleteForever`/`emptyTrash` — each wired to a button |
| Repository | `TaskRepository(db)` |
| Room Flow → Compose auto-update | every list/detail/stats/history flow |
| Persistence across restart | Room file `taskmanager.db`; seed only when `COUNT(*) == 0` |
| Consistency across navigation / rotation | ViewModels + `SavedStateHandle`; bottom-bar `saveState/restoreState` |

## Advanced feature: Activity history, Undo, Trash

Every create / edit / status change / delete is written to `activity_log` **in the same transaction**
as the task change, together with a *snapshot of the task before the change* (`@Embedded(prefix="before_")`).

- **History tab** — chronological log (`observeRecent(200)`), colour-coded by type, tap → task detail.
  Entries that were undone are struck through. Each task's own entries also appear on its Detail screen.
- **Undo** — the card at the top shows the latest not-undone, undoable action (`observeLastUndoable`).
  `repository.undoLast()` reverts by type: CREATED → remove the task; EDITED / STATUS_CHANGED → restore the
  snapshot; DELETED → un-delete. The entry is marked `undone` and an UNDONE entry is appended, so undo
  itself is in the history. The Tasks screen's "marked done / reopened" snackbar has the same Undo action.
- **Trash** — `delete` is a soft delete (`deleted_at`). The Trash tab lists those tasks with
  **Restore** and **Delete forever** (confirmed). *Empty trash* permanently removes all. Permanent
  deletion also invalidates that task's pending undo entries so Undo never points at a missing row.
- Edge cases handled: undo with nothing to undo, undo of a task that was deleted forever, restore of an
  already-active task, duplicate seeding, empty log/trash states.

The whole flow — create → status → edit → undo ×2 → trash → undo (restore) → empty trash → undo (nothing) —
was exercised against an in-memory implementation of the DAOs (same repository code) before packaging.
