# How TaskWright should feel

TaskWright replaces Todoist and TickTick for people who want a plain to-do list: things to do, when they are due,
and which matter most. People who switch should feel at home on day one: the buttons sit where their thumbs expect
them and every action works the way they already know.

This page is written **clean-room**. It describes how Todoist and TickTick behave, where their buttons sit and how
their screens are laid out, as anyone who uses them sees it, in our own words. No code, artwork, icons, illustrations
or text was copied from them, and nothing here may be. TaskWright writes its own code, draws its own icons, uses its
own colours, and words things in its own voice.

## What people already know (keep it)

"Since" says which TaskWright version first matched.

| Habit | Seen in | TaskWright | Since |
|---|---|---|---|
| A bottom bar with four places: **Inbox**, **Today**, **Upcoming** and **Browse** (everything else); the open one sits on a tinted pill | Todoist | Same four, same order. | 0.0.3 |
| Today's place in the bottom bar shows **today's date** on a small calendar page, not a generic icon | Todoist | Same idea, our own drawing: the day's number on a little page, filled when Today is open. It turns over at midnight. | 0.0.5 |
| The page title sits large at the top left; Today shows how many tasks are left under it | Todoist | Same, with the count under the title on Inbox, Today and your lists. | 0.0.3 |
| A **Display** button in the top bar opens a sheet: show completed tasks on or off, and how to sort; a Done button closes it | Todoist | Same sheet. Sorting is offered on lists; Today and Upcoming keep their own order. | 0.0.3 |
| A **⋮** button next to it for the rest of the page's actions, on every page | Todoist | On Inbox, Today, Upcoming and your lists: **Share** the page as a checklist. Your own lists add Edit and Delete. | 0.0.5 (lists since 0.0.3) |
| A square-ish **+** button with rounded corners at the bottom right, above the bottom bar, on every page, Search included | Todoist | Same place and shape, in TaskWright's indigo. | 0.0.3 (place since 0.0.2) |
| Quick add is a small sheet over the keyboard: a title line with an example as the hint, then **one row of chips**, the list first and then the date, with a rounded send button at the end of that row | Todoist | Same row: list, Date, Priority, then send. A description line sits under the title. In Today the date starts on Today; in a list, the list is already picked. | 0.0.5 (sheet since 0.0.3) |
| After adding, the box stays open for the next task | Todoist | Same. | 0.0.2 |
| Picking a date: quick choices first (Today, Tomorrow, This weekend, Next week, No date), each with the day it means, then a calendar | both | Same sheet everywhere: quick add, swipe, long-press and the task sheet. | 0.0.3 |
| The date sheet also holds a **time** and a **repeat** for the task | both | Time, Reminder and Repeat sit between the quick choices and the calendar; picking one keeps the sheet open, picking a day closes it. | 0.0.6 |
| A task can have a **time** on its date, shown next to the date on its card ("Tomorrow 9:00"); in a day's list, tasks with a time come first, in time order | both | Same. Times follow the phone's 12- or 24-hour clock and turn red once they've passed. | 0.0.6 |
| A **reminder** at the task's time, or a while before; tap it to open the task, or tick the task off right from the reminder | both | Giving a task a time adds a reminder at that time; make it 5 minutes to a day before, or none. The reminder has a Complete button, and a small alarm mark sits on the card. | 0.0.6 |
| **Snooze** a reminder: put it off for a while from the reminder itself, without moving the task | both | The reminder has Snooze 10 min and Snooze 1 hour next to Complete. Once a reminder has rung, the task sheet has Snooze beside it, with 10 minutes, 1 hour and tomorrow at 9:00, and says until when; Stop snoozing takes it back. The task keeps its date and time. | 0.2.0 |
| **Repeating tasks**: every day, weekday, week, month or year, or every few of those; ticking one off moves it to its next date, and a small repeat mark sits next to the date | both | Same choices. A late one skips the dates it missed; its sub-tasks untick for next time; the 31st becomes the month's last day in shorter months. | 0.0.6 |
| Four priorities called **Priority 1** (red flag) to **Priority 4** (no colour), Priority 4 being the normal one | Todoist | Same names and colours; chips say P1, P2, P3. | 0.0.3 (colours since 0.0.2) |
| The round circle takes the priority colour; tap it to complete, with **Undo** at the bottom | both | Same. | 0.0.2 |
| Tasks sit on soft cards. Under the title: the **start of the description in grey**, on one line; then the date (green for today, orange for tomorrow, purple for later this week, red when late), sub-task progress such as 0/2, and on the right the list it belongs to | Todoist | Same arrangement and colours. | 0.0.5 (description line; the rest since 0.0.3) |
| **Today**: a heading with the full date ("Thursday, Dec 10"); late tasks above it under **Overdue**, with a way to move them all at once | Todoist | Same, with **Reschedule** next to Overdue. | 0.0.3 |
| **Upcoming**: the month and a strip of this week's days at the top, today in a filled circle, a dot under days that have tasks; tap a day to jump to it. Below, every day in order, "Friday, Dec 11 · Tomorrow", with empty days shown faintly | Todoist | Same strip and list. The strip follows the list as you scroll; swipe it for other weeks, tap the month for a calendar. | 0.0.3 (follows the list since 0.0.4) |
| **Inbox** is where tasks land when you don't pick a list; empty, it explains that | both | Same, in our own words. | 0.0.2 |
| **Browse** holds Search, your lists (with a + to add one and a coloured # in front of each, and how many tasks are left), and the rest | Todoist | Search, My lists, Completed, Trash, Back up, Restore from backup, About. | 0.0.3 (backup since 0.2.0) |
| **Search** is a page under Browse that keeps the bottom bar (Browse still lit) and the + button: a back arrow, a rounded search box, and quick links in the accent colour | Todoist | Same; the quick links go to Inbox, Today (with its date mark) and Upcoming, and it finds tasks and lists as you type. Found tasks swipe and long-press like anywhere else. | 0.0.5 (page since 0.0.3) |
| Tapping a task opens it in a sheet that slides up over the list: the list's name at the top (tap to move it) with ⋮ beside it, the title with its circle, the date, a priority button, the description and **+ Add sub-task** | Todoist | Same sheet; ⋮ holds Share and Delete. Everything saves as you type. | 0.0.3 (Share since 0.0.5) |
| Swipe right to complete, swipe left to pick a new date | Todoist | Same directions. Long-press opens the other actions, Share among them. | 0.0.2 |
| Completed tasks stay out of sight unless you turn them on | both | Off by default; turn on with Display. A Completed page in Browse shows everything done, by day. | 0.0.3 |
| Deleted tasks can be brought back | both | Trash keeps them 30 days. | 0.0.2 |
| A **backup** you can keep, and restore from | both | Back up in Browse saves every list and task to one file wherever you pick, through Android's own file picker; there's no account to sync with. Restore from backup asks first: merge it with what's on the phone (nothing is deleted), or replace everything. | 0.2.0 |
| A **home-screen widget** listing today's tasks or one list: a round tick to complete each, tap a task to open it, a + to add one without opening the app | both | Same. Pick Today, the Inbox or one of your lists when placing it; long-press it later to change. It resizes, follows dark mode, turns over at midnight, and late tasks show their date in red. | 0.0.5 |
| A small **add widget**: one tap opens quick add over the home screen | both | Same; the task goes to the Inbox, and quick add stays open for the next one. | 0.0.5 |
| **Share** a task or a whole list as text, into messages or notes | both | A task shares as its name, date and priority, description and sub-tasks as a checklist; a page shares as a checklist under its name. It goes through Android's share menu, never the internet. | 0.0.5 |
| **Share into** the app from anywhere: pick it in another app's share menu and the text becomes a task | both | "Add to TaskWright" opens quick add over that app with the text filled in: a subject or the first line becomes the title, the rest the description. | 0.0.5 |
| Long-press the app icon for **shortcuts** | both | Add task, Today, Upcoming and Search. | 0.0.5 |

## What people put up with (leave it out)

These are the parts of those apps that TaskWright removes on purpose:

- Sign-up and an onboarding questionnaire (your name, a photo, how you manage tasks today) before the first task.
  TaskWright opens straight on Today.
- Asking to turn on morning and evening notifications and a daily e-mail during setup. TaskWright asks for nothing
  until you set your first reminder, and then only for what reminders need.
- "Try Pro" banners, a free-trial pop-up, and Pro badges on layouts, deadlines, locations, reminders, themes and app
  icons. Everything TaskWright has is free.
- An intro video, a getting-started project full of sample tasks, a floating help button, and help pages that open in
  a browser.
- Account, team, invite-people, templates, calendar-sync, "copy link" and "e-mail tasks to Inbox" features. Tasks stay
  on the phone; TaskWright has no internet permission.
- A notifications bell, comments and an activity log on every project, and a "recently visited" history in Search.
  TaskWright keeps no record of where you've been; its Search offers the same three quick links every time.
- AI assistants, productivity scores, streaks and karma. A to-do list shouldn't judge you.

## Not yet (on the way)

These are familiar and free in those apps, and planned for later TaskWright versions:

- Board and calendar layouts, and a few-days-at-a-time layout for Upcoming.
- More than one reminder on a task, and repeats on several days of the week (every Monday and Thursday).
- Labels and filters, comments on a task, and typing dates in the title ("tomorrow").

## Versions

- **0.0.2:** tasks saved on the phone, Inbox and your own lists with colours, quick add, Today, Upcoming, Completed,
  task details with sub-tasks, swipe and long-press actions, sort, search, Trash. No permissions.
- **0.0.3:** checked against how Todoist works: bottom bar, Display sheet, Upcoming week strip, task sheet,
  Priority 1 to 4, the date sheet with a calendar, Browse and Search pages. No permissions.
- **0.0.4:** fixes from daily use: dates move on at midnight, Back goes to Today before leaving, the Upcoming strip
  follows the list, firmer swipes, and clearer screen-reader labels. No permissions.
- **0.0.5:** widgets and sharing: a task widget and an add widget, sharing tasks and pages out and text in,
  app-icon shortcuts; checked against Todoist again for the Today date icon, the description line on cards,
  the quick add chip row, and Search keeping the bottom bar. No permissions.
- **0.0.6:** times, reminders and repeating tasks, in the task sheet, cards, Today, Upcoming and the widget. Asks for
  notifications (Android 13 and newer) and, on Android 14 and newer, offers Alarms & reminders, both only the first
  time you set a reminder.
- **0.0.7:** fixes: the full month name above the Upcoming strip, a typed-in time picker on short screens, and
  changing a thousand or more tasks at once on Android 9 to 11. No change to permissions.
- **0.1.0:** the first test release, with the same features as 0.0.7: the release APK is signed with Plainwright's
  own key and comes with a SHA-256 checksum, and the store listing is in `fastlane/`. No change to permissions.
- **0.2.0:** a backup file, saved and restored through Android's file picker, with merge or replace; and snoozing a
  reminder, from the reminder or the task sheet. No change to permissions.
- **0.3.0:** sections in a list, which fold, and your own order by dragging tasks by a handle, also between sections. No
  change to permissions.
- **0.4.0:** dates, repeats, priorities, lists and labels typed in the title, several reminders on a task, repeating on chosen days,
  and labels with a page each. No change to permissions.
- **Later:** see "Not yet" above, plus import from Todoist and TickTick exports.
