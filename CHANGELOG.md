# Changelog

Everything added, changed or removed in TaskWright, newest first.
Versions follow major.minor.patch. 1.0.0 will be the first public release, as part of Plainwright 1.0.

## [0.0.5] - 2026-12-11

Widgets and sharing: TaskWright on the home screen, and tasks in and out of other apps through Android's share
menu. A second pass over the Todoist screenshots brought a few more things where people expect them.

### Added
- A task widget for the home screen. It shows Today (late tasks first, their date in red) or a list you pick when
  you place it; long-press it to pick again. Tick a task's circle to complete it, tap a task to open it in
  TaskWright, tap the title to open that page, and + to add a task without opening the app. It resizes, follows
  dark mode, and moves on to the new day at midnight.
- An add widget: a one-tap + that opens quick add over the home screen. Tasks go to the Inbox, and quick add stays
  open for the next one.
- Long-press TaskWright's icon for shortcuts: Add task, Today, Upcoming and Search.
- Share a task from its ⋮ menu or the long-press sheet: its name, date and priority, description, and sub-tasks as a
  checklist.
- Share a page from its ⋮ menu: Today, Upcoming, the Inbox or any list, as a checklist of what's left to do.
- "Add to TaskWright" in other apps' share menus: quick add opens over that app with the shared text filled in.
  A subject or the first line becomes the title and the rest the description.

### Changed
- The Today tab in the bottom bar shows today's date on a small calendar page.
- Task cards show the start of the description in grey under the title, instead of a small notes mark.
- Quick add puts the list, date and priority chips in one row with the send button at its end.
- Search is a page under Browse that keeps the bottom bar and the + button; found tasks swipe and long-press like
  everywhere else. Its Today link carries the date mark.
- Inbox, Today and Upcoming now have a ⋮ menu too, for Share.
- A task added just as quick add closes is always saved.

### Permissions
- None. The widgets update without any permission: the midnight update uses an alarm that doesn't wake the phone,
  and sharing goes through Android's share menu, never the internet.

## [0.0.4] - 2026-12-11

Fixes from using 0.0.3 every day: dates that stayed on yesterday, a Back button that left too soon, an Upcoming
strip that lost its place, accidental swipes, and clearer labels for screen readers. No new features.

### Fixed
- Today, Upcoming and the date colours move on at midnight and whenever you come back to TaskWright, instead of
  staying on yesterday until something else changed.
- Back from Inbox, Upcoming or Browse goes to Today first, instead of closing TaskWright.
- Upcoming: the week strip follows the list as you scroll, and swiping the strip or tapping its arrows moves the list
  to that week. Picking a day far ahead, in the strip or the calendar, now gets there; before, nothing happened past
  the last day with a task. The previous-week arrow is off on this week, since Upcoming has no past days.
- Upcoming: the day at the top of the list is ringed in the strip, and + starts new tasks on that day instead of
  always on today.
- A swipe has to cover 40% of a card before it completes a task or opens the date sheet, so a sideways nudge while
  scrolling no longer ticks a task off.
- With completed tasks shown, a late task you tick off today stays in Today, and under today in Upcoming, instead of
  vanishing.
- On Saturday and Sunday the date sheet calls the following Saturday "Next weekend" instead of "This weekend".
- Sorting a list by name puts accented letters with their base letter ("Éclair" next to "Egg"), not after Z.
- Dark mode: the tick on a completed Priority 4 task was white on light grey; it is now dark and easy to see.
- Long list names in quick add and the task sheet end in "…", so the arrow beside them stays in view.
- A new list no longer shows "Inbox" as its title for a moment after you make it.
- The list colour dots fit on small phones, and the whole space around each dot can be tapped.

### Accessibility
- The round tick tells screen readers whether a task is done and which task it is; sub-task checkboxes say which
  sub-task they tick.
- List colours are read out by name with the picked one marked, and the priority flags in the long-press sheet say
  which one is set.
- Days in the Upcoming strip are read as full dates, with "has tasks" on busy days.
- In the Display sheet, "Completed tasks" is one switch instead of a row and a separate switch.
- The date in the task sheet says what tapping it does.

### Permissions
- None.

## [0.0.3] - 2026-12-10

A "feels like home" pass: TaskWright was checked against real screenshots of Todoist and changed to match where
buttons sit and how things work. docs/FEEL.md was rewritten from what the screenshots show.

### Changed
- Moving around: a bottom bar with Inbox, Today, Upcoming and Browse replaces the side menu.
  Browse holds Search, your lists (with + to add one), Completed, Trash and About.
- Top bar: the page title with the number of tasks left under it, a Display button and, on your own lists, a ⋮ menu.
- Display sheet: show completed tasks on or off (off by default), and on lists, how to sort. It replaces the sort
  menu and the folded Completed section.
- Upcoming: the month and a strip of this week's days at the top, today circled and a dot under busy days.
  Tap a day to jump to it, swipe the strip or use the arrows for other weeks, tap the month for a calendar.
  Every day is listed in order, empty days shown faintly.
- Day headings read "Thursday, Dec 10 · Today"; Today shows the full date over today's tasks.
- Tapping a task opens it in a sheet over the list instead of a new screen: the list at the top (tap to move it),
  the title, description, date, priority and sub-tasks.
- Priorities are called Priority 1 (red) to Priority 4 (no colour), with P1 to P3 on chips.
- Quick add: a title with an example hint and a description line, then Date and Priority, and below them the list
  on the left and send on the right.
- Picking a date is one sheet everywhere: Today, Tomorrow, This weekend, Next week and No date, each with its day,
  then a calendar.
- Task cards: dates are green for today, orange for tomorrow, purple later this week and red when late; the list
  a task belongs to sits on the right, with a # in its colour.
- The + button has rounded corners instead of being round, and sits above the bottom bar on every page.
- Search is its own page from Browse, finds lists as well as tasks, and offers Inbox, Today and Upcoming before you type.

### Added
- Reschedule next to Overdue in Today moves every late task to a new day at once, with Undo.
- An Inbox empty state that says what the Inbox is for.

### Permissions
- None.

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
