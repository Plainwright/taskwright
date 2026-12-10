# Changelog

Everything added, changed or removed in TaskWright, newest first.
Versions follow major.minor.patch. 1.0.0 will be the first public release, as part of Plainwright 1.0.

## [0.0.2] - 2026-12-10

### Added
- Tasks, saved on the phone. Each task has a title, an optional due date, a priority, a list, a description and sub-tasks.
- A round + button at the bottom right opens quick add: type the title, tap Date (Today, Tomorrow, Next week or a calendar),
  Priority (high, medium, low or none, each with its flag colour) and List, then send. The box stays open for the next task.
- Lists: Inbox is there from the start; make your own with a name and one of nine colours, rename them or delete them.
  Deleting a list moves its tasks to the Trash, where they can be restored to the Inbox.
- Side menu with Today, Upcoming, Inbox, your lists with open-task counts, Completed, Trash and About.
- Today: late tasks in red at the top, then today's tasks, most important first. TaskWright opens here.
- Upcoming: late tasks, then one heading per day.
- Each list has a folded Completed section at the bottom; the Completed page shows everything done, by day.
- Tap the round tick to complete a task, with Undo. Swipe right to complete, swipe left to pick a new date.
  Long-press for complete, date, priority, move to list and delete.
- Task screen: change the title, date, priority and list, write a description, and tick off sub-tasks. Saves as you type.
- Sort a list by due date, priority, date added or name; remembered between visits.
- Search across titles, descriptions and sub-tasks, as you type.
- Trash: tasks stay 30 days, then are deleted for good. Restore one, delete one now, or empty the Trash.
- docs/FEEL.md: how TaskWright should feel to people coming from Todoist and TickTick, written clean-room.

### Removed
- The 0.0.1 placeholder screen.

### Permissions
- None. Reminders, and the Notifications permission they need, come in a later version.

## [0.0.1] - 2026-12-10

### Added
- App setup: Kotlin and Jetpack Compose, for Android 9 (API 28) and newer.
- Application ID `app.plainwright.task`.
- Task list with an empty state. Lists, due dates and reminders come in the next versions.
- About Plainwright screen, from plainwright-common.
- TaskWright app icon, including the themed icon on Android 13 and newer.
- Backup rules: tasks can move straight to a new phone but are never copied to a cloud account.
- Automatic build and tests on GitHub Actions for every push and pull request.

### Permissions
- None in this version. Notifications and Alarms and reminders arrive with reminders, asked only when you set your first reminder. TaskWright never asks for internet access.
