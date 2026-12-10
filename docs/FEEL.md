# How TaskWright should feel

TaskWright replaces Todoist and TickTick for people who want a plain to-do list: things to do, when they are due,
and which matter most. People who switch should feel at home on day one: the buttons sit where their thumbs expect
them and every action works the way they already know.

This page is written **clean-room**. It describes what those apps do, from using them as a normal user on a
phone (December 2026). No code, artwork, icons or text was copied from them, and nothing here may be. TaskWright
writes its own code, uses its own icon and colours, and words things in its own voice.

## What people already know (keep it)

| Habit | Seen in | TaskWright |
|---|---|---|
| A round **+** button at the bottom right adds a task | both | Same place. It opens a small sheet at the bottom with the keyboard already up. |
| Quick add: type the title, then tap small buttons for date, priority and list, then send | both | Same. The date button offers Today, Tomorrow, Next week and a calendar. |
| After adding, the box stays open for the next task | Todoist | Same. Press Enter or the send arrow to add and keep going; swipe the sheet down when done. |
| The app opens on **Today**: overdue tasks at the top, then today's | both | Opens on Today. Overdue tasks sit in their own group with their dates in red. |
| **Upcoming** shows the days ahead, one heading per day | both | One heading per day: Today, Tomorrow, then weekday and date. |
| **Inbox** is the list every new task lands in unless you pick another | both | Inbox is there from the start and can't be deleted. |
| Your own lists in a side menu, each with a colour dot | TickTick (drawer), Todoist (projects) | Side menu with Inbox, Today, Upcoming, then your lists with their colour, then New list. |
| Four priorities shown as a coloured flag: red, orange, blue, none | both | Same four levels and the same colour order. The tick circle takes the priority colour too. |
| Tap the round circle to complete; the task slides away and **Undo** appears at the bottom | both | Same, with a short Undo. |
| Swipe a task right to complete it, left to pick a new date | Todoist (defaults) | Same directions. Long-press opens the other actions. |
| Completed tasks are tucked into a **Completed** section at the bottom of a list | TickTick | A folded Completed section under each list, plus a Completed page in the side menu. |
| Tap a task to open it: title, date, priority, list, a description, and sub-tasks as a checklist | both | Same screen. Everything saves as you type; there is no Save button. |
| Sort a list by date, priority, date added or name | both | Same four, from the sort button in the list's top bar. |
| Search from the top bar, results as you type | both | Searches titles and descriptions, open tasks first. |
| Deleted tasks can be brought back | both | Trash keeps them 30 days; restore or delete for good. |

## What people put up with (leave it out)

These are the parts of those apps that TaskWright removes on purpose:

- Sign-up, sign-in and an onboarding questionnaire before the first task. TaskWright opens on Today.
- Paywalls, Premium badges on half the menu, trial banners, "Upgrade" buttons and locked themes. Everything is free.
- Banners for features you didn't ask for (AI assistants, habit trackers, focus timers, what's new).
- Sending your tasks to someone's server. Tasks stay on the phone; TaskWright has no internet permission.
- Productivity scores, streaks and karma. A to-do list shouldn't judge you.
- Asking for notification permission on first launch. TaskWright asks for nothing until a feature needs it.

## Versions

- **0.0.2:** tasks saved on the phone, Inbox and your own lists with colours, quick add with date, priority and list,
  Today, Upcoming, Completed, task details with sub-tasks, swipe and long-press actions, sort, search, Trash.
  No reminders yet, so no permissions at all.
- **Later:** due times and reminders (the first version to ask for Notifications), repeating tasks, a board view,
  a home-screen widget, typing dates in the title ("tomorrow 5pm"), backup file, import from Todoist and TickTick exports.
