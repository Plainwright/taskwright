# Changelog

Everything added, changed or removed in TaskWright, newest first.
Versions follow major.minor.patch. 1.0.0 will be the first public release, as part of Plainwright 1.0.

## [0.5.0] - 2026-12-26

Your lists as a board, and your tasks from Todoist.

### Added
- **Board view.** Any list can show its sections side by side, as columns: Display, then Board. Hold a card and drag it to
  another column, and in My order also to a place in it. Each list remembers how you look at it.
- **Import from Todoist**, in Browse: pick a project exported as CSV, or a whole Todoist backup. Projects become lists, with
  their sections, descriptions, priorities, labels, dates and repeats. Tasks under a task become its sub-tasks, and comments go in the
  description. Importing the same file again adds nothing twice. Todoist leaves completed tasks out of these files.
  A date TaskWright can't read, such as one in another language, stays as words in the description.
- **Check for a new version**, in About Plainwright: opens this app's page on plainwright.app in your browser, where the newest
  version and its download are. TaskWright itself still never goes online.
- **Downloads for the other apps**, in the same place: each Plainwright app you can already get has a Download button.

### Changed
- **A smaller download**: about 1.7 MB instead of 3.3 MB. The code in the APK is compressed now; nothing was taken out.

### Permissions
- No change since 0.4.0. Still no internet access.

## [0.4.0] - 2026-12-23

Type the date with the task, more than one reminder, chosen days of the week, and labels.

### Added
- **Dates in the title.** Type "Call Sam tomorrow 5pm" in quick add and the task is due tomorrow at 5 PM, called "Call Sam".
  It knows days, dates, "in 3 days", "next week", times and repeats such as "every mon and thu". Also p1 to p4 for the
  priority, #List for one of your lists and @label for a label. What it read is coloured as you type; Keep as text leaves the
  words alone. All of it happens on the phone.
- **More than one reminder** on a task, up to five: tick as many as you like, such as 1 day before and at the time.
- **Repeat on chosen days**, such as every Monday and Thursday, in Repeat.
- **Labels**, to group tasks from different lists. Add them in the task, in its long-press menu, or with @ in quick add.
  Browse lists every label; tap one for its tasks, and rename or remove it from its ⋮. Search finds labels too.
- Backups hold all of this. Backups from older versions still open, and 0.3.0 can read these.

### Development
- The database moves to version 5: a task's extra reminders and its labels. Tasks are kept as they are.
- 22 new unit tests, with dozens of titles to read a date from, and dozens to leave alone.

### Permissions
- No change since 0.3.0. Still no internet access.

## [0.3.0] - 2026-12-23

Sections inside a list, and your own order by dragging.

### Added
- **Sections.** Add section in a list's ⋮ menu puts a heading in it. Tap a heading to fold it or open it again, + adds a
  task under it, and its ⋯ renames it, moves it up or down, or deletes it. Deleting a section keeps its tasks in the list.
- Move a task to a section with Move to section in its long-press menu.
- **My order**, under Sorting in Display: every task in a list then has a handle at its right. Hold it and drag to put the
  task where you want it, also into another section. New tasks come last. TalkBack offers Move up and Move down instead.
- List widgets and shared lists follow the sections and your order. A shared list names its sections.
- Backups hold sections and your order. Backups from older versions still open.

### Development
- The database moves to version 4: a table of sections, and a task's section and place. Tasks are kept as they are.
- 8 new unit tests, one of which drags every task of a list to every place in it.

### Permissions
- No change since 0.2.0. Still no internet access.

## [0.2.0] - 2026-12-22

A backup file you keep yourself, and snoozing a reminder.

### Added
- Back up, in Browse: saves every list and task, done and trashed ones too, with their dates, times, reminders,
  repeats and sub-tasks, to one file wherever you pick, such as Downloads, a USB stick or a cloud folder another app
  provides. It goes through Android's own file picker, so TaskWright needs no storage permission.
- Restore from backup, in Browse: pick a backup file and TaskWright says what's in it, then asks how to restore it.
  **Merge** adds the backup's tasks and lists; a task on both keeps the copy changed last, and nothing is deleted.
  **Replace everything** deletes every task and list on the phone, the Trash too, then puts in the backup's; it is
  marked in red and says it can't be undone. Nothing changes until you choose. Restored reminders still to come ring
  as before; ones whose time has passed don't ring again. A task whose list isn't there goes to the Inbox.
- A file that isn't a TaskWright backup, is from another Plainwright app or a newer TaskWright, or is damaged is
  turned down with a message saying which, and nothing is changed.
- Snooze, on a reminder: Snooze 10 min and Snooze 1 hour sit next to Complete. The reminder goes away and comes back
  then, with the task's date and time left as they were.
- Snooze in the task sheet, once a task's reminder has rung: 10 minutes, 1 hour or tomorrow at 9:00. The sheet says
  "Snoozed until …", and Stop snoozing takes it back.
- A snoozed reminder rings on the minute like any other, and still rings after the phone restarts, after TaskWright
  is updated and when the clock or time zone changes. Changing the task's date, time or reminder, or completing it,
  ends the snooze.

### Changed
- The backup layout is the one NoteWright uses (`"format": "plainwright-backup"`), with `"app": "taskwright"`, lists
  and tasks. Dates and times in it are written as "2026-12-18" and "09:30", as on the phone's clock.

### Fixed
- Undo after swiping a task done brings it back. The task used to be completed again the moment it came back, so it
  looked as if Undo did nothing. Reported by a tester.

### Permissions
- No change since 0.1.0: notifications, alarms & reminders and run at startup, all for reminders. Backups need no
  permission, and there is still no internet access.

## [0.1.0] - 2026-12-16

The first test release, with the same features as 0.0.7. The APK on the Releases page is signed and has a SHA-256
checksum next to it.

### Added
- Release APKs are signed with Plainwright's own key, and each one comes with a SHA-256 checksum, so you can check
  that the file you downloaded is the one built from this source.
- The store listing (name, descriptions and what's new) in `fastlane/metadata/android/en-US/`, where F-Droid reads it.

### Changed
- Release APKs no longer carry the list of libraries the build tools add by default, which was encrypted so that
  only Google could read it.

### Permissions
- No change since 0.0.7: notifications, alarms & reminders and run at startup, all for reminders. Still no
  internet access.

## [0.0.7] - 2026-12-16

Small fixes to 0.0.6. No new features.

### Fixed
- Upcoming: the month above the week strip uses all the room up to the arrows, so long months like "December 2026"
  show in full instead of being cut short.
- The time picker switches to typing in the time when the window is short, such as a phone turned sideways or a
  large font size, and its content scrolls, so OK and Cancel are always reachable.
- Completing, rescheduling, moving, trashing, restoring or deleting a thousand or more tasks at once no longer
  crashes on Android 9 to 11, which limit how many tasks one database query can name. The tasks are changed a few
  hundred at a time, all in one go.

### Permissions
- No change since 0.0.6.

## [0.0.6] - 2026-12-16

Times, reminders and repeating tasks: a task can be due at a time, remind you then or a while before, and come back
every day, weekday, week, month or year.

### Added
- A time on a task's date. Pick it in the date sheet, from quick add, a swipe, a long-press or the task sheet. Cards
  show it next to the date ("Tomorrow 9:00"), or on its own under the day headings in Today and Upcoming. Times follow
  the phone's 12- or 24-hour clock and turn red once they've passed.
- Reminders. Giving a task a time adds a reminder at that time; make it 5, 10, 15 or 30 minutes, 1 or 2 hours or a day
  before, or turn it off, in the date sheet or the task sheet. A small alarm mark shows on the card. The reminder
  shows the task's name, when it's due and its list: tap it to open the task, or tap Complete to tick it off without
  opening TaskWright.
- Reminders still ring after the phone restarts, after TaskWright is updated, and when you change the clock or travel
  to another time zone: a task at 9:00 rings at 9:00 on the phone's clock, wherever you are. A reminder missed while
  the phone was off shows when it's back on, if it's less than a day old.
- Completing a task, moving it to the Trash or giving it another time takes its reminder away, including one already
  on screen.
- Repeating tasks: every day, every weekday (Monday to Friday), every week, month or year on the task's day, or every
  so many days, weekdays, weeks, months or years. Completing one moves it to its next date with its sub-tasks unticked,
  and Undo puts it back. A late one skips the dates it missed, so its next date is always after today. A task on the
  31st moves to the last day of shorter months and back to the 31st after; one on February 29 is on the 28th in other
  years. A repeat mark shows next to the date on cards, and the task sheet says how it repeats ("Every month on the
  31st").
- The task widget shows times and the repeat mark, turns a time red once it has passed, and ticking a repeating task
  there moves it to its next date, as in the app.
- Sharing a task includes its time and how it repeats; sharing a page includes the times.

### Changed
- The date sheet has Time, Reminder and Repeat between the quick choices and the calendar. Picking one of those keeps
  the sheet open; picking a day closes it, as before.
- Today and each day in Upcoming list tasks with a time first, in time order, then the rest, most important first.
  Sorting a list by due date puts earlier times first within a day.
- Moving a repeating task to another day makes it repeat from that day. "No date" removes the time, reminder and
  repeat too.
- Reschedule in Today moves late tasks to a new day and keeps each one's time.

### Permissions
- **Notifications**, on Android 13 and newer: asked the first time you set a reminder, and never again. If you say no,
  TaskWright says plainly what that means: your tasks keep their times and late ones still show in Today, and the
  task sheet offers Turn on, which opens Android's notification settings. On Android 9 to 12, notifications are
  allowed unless you turn them off.
- **Alarms & reminders**, so reminders ring on the minute: not needed on Android 9 to 11, and allowed from the start on
  Android 12 and 13. On Android 14 and newer, the first time you set a reminder (after notifications), TaskWright
  explains it once and offers to open the page where you allow it. Without it, reminders still come, up to about an
  hour late, and the task sheet says so.
- **Run at startup**: granted when TaskWright is installed and never asked. It lets TaskWright set reminders again
  after the phone restarts.
- Still no internet access, no ads and no account.

## [0.0.5] - 2026-12-11

Widgets and sharing: TaskWright on the home screen, and tasks in and out of other apps through Android's share
menu. A second look at Todoist brought a few more things where people expect them.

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

A "feels like home" pass: TaskWright was checked against how Todoist works and changed to match where buttons sit
and how things work. docs/FEEL.md was rewritten to match.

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
