# How TaskWright should feel

TaskWright replaces Todoist and TickTick for people who want a plain to-do list: things to do, when they are due,
and which matter most. People who switch should feel at home on day one: the buttons sit where their thumbs expect
them and every action works the way they already know.

This page is written **clean-room**. Version 0.0.3 was checked against a set of screenshots of Todoist on Android
(December 2026), taken by us as a normal user, plus general use of both apps. It describes behaviour, layout and
where buttons sit, in our own words. No code, artwork, icons, illustrations or text was copied from them, and nothing
here may be. TaskWright writes its own code, uses its own icon and colours, and words things in its own voice.
The screenshots are not kept in this repository.

## What people already know (keep it)

"Since" says which TaskWright version first matched.

| Habit | Seen in | TaskWright | Since |
|---|---|---|---|
| A bottom bar with four places: **Inbox**, **Today**, **Upcoming** and **Browse** (everything else) | Todoist | Same four, same order. | 0.0.3 |
| The page title sits large at the top left; Today shows how many tasks are left under it | Todoist | Same, with the count under the title on Inbox, Today and your lists. | 0.0.3 |
| A **Display** button in the top bar opens a sheet: show completed tasks on or off, and how to sort; a Done button closes it | Todoist | Same sheet. Sorting is offered on lists; Today and Upcoming keep their own order. | 0.0.3 |
| A **⋮** button next to it for the rest of the page's actions | Todoist | On your own lists: edit and delete the list. | 0.0.3 |
| A square-ish **+** button with rounded corners at the bottom right, above the bottom bar, on every page | Todoist | Same place and shape, in TaskWright's indigo. | 0.0.3 (place since 0.0.2) |
| Quick add is a small sheet over the keyboard: a title line with an example as the hint, a description line, then **Date** and **Priority** buttons, and below them the list on the left and a send button on the right | Todoist | Same layout. In Today the date starts on Today; in a list, the list is already picked. | 0.0.3 |
| After adding, the box stays open for the next task | Todoist | Same. | 0.0.2 |
| Picking a date: quick choices first (Today, Tomorrow, This weekend, Next week, No date), each with the day it means, then a calendar | both | Same sheet everywhere: quick add, swipe, long-press and the task sheet. | 0.0.3 |
| Four priorities called **Priority 1** (red flag) to **Priority 4** (no colour), Priority 4 being the normal one | Todoist | Same names and colours; chips say P1, P2, P3. | 0.0.3 (colours since 0.0.2) |
| The round circle takes the priority colour; tap it to complete, with **Undo** at the bottom | both | Same. | 0.0.2 |
| Tasks sit on soft cards. Under the title: the date (green for today, orange for tomorrow, purple for later this week, red when late), sub-task progress such as 0/2, and on the right the list it belongs to | Todoist | Same arrangement and colours. | 0.0.3 |
| **Today**: a heading with the full date ("Thursday, Dec 10"); late tasks above it under **Overdue**, with a way to move them all at once | Todoist | Same, with **Reschedule** next to Overdue. | 0.0.3 |
| **Upcoming**: the month and a strip of this week's days at the top, today circled, a dot under days that have tasks; tap a day to jump to it. Below, every day in order, "Friday, Dec 11 · Tomorrow", with empty days shown faintly | Todoist | Same strip and list. The strip follows the list as you scroll; swipe it for other weeks, tap the month for a calendar. | 0.0.3 (follows the list since 0.0.4) |
| **Inbox** is where tasks land when you don't pick a list; empty, it explains that | both | Same, in our own words. | 0.0.2 |
| **Browse** holds Search, your lists (with a + to add one and a coloured # in front of each), and the rest | Todoist | Search, My lists, Completed, Trash, About. | 0.0.3 |
| **Search** is its own page from Browse: a search box at the top and quick links back to Inbox, Today and Upcoming | Todoist | Same; it finds tasks and lists as you type. | 0.0.3 |
| Tapping a task opens it in a sheet that slides up over the list: the list's name at the top (tap to move it), the title with its circle, the date, a priority button, the description and **+ Add sub-task** | Todoist | Same sheet; everything saves as you type. | 0.0.3 (contents since 0.0.2) |
| Swipe right to complete, swipe left to pick a new date | Todoist | Same directions. Long-press opens the other actions. | 0.0.2 |
| Completed tasks stay out of sight unless you turn them on | both | Off by default; turn on with Display. A Completed page in Browse shows everything done, by day. | 0.0.3 |
| Deleted tasks can be brought back | both | Trash keeps them 30 days. | 0.0.2 |

## What people put up with (leave it out)

These are the parts of those apps that TaskWright removes on purpose:

- Sign-up and an onboarding questionnaire (your name, a photo, how you manage tasks today) before the first task.
  TaskWright opens straight on Today.
- Asking to turn on morning and evening notifications and a daily e-mail during setup. TaskWright asks for nothing.
- "Try Pro" banners, a free-trial pop-up, and Pro badges on layouts, deadlines, locations, reminders and themes.
  Everything TaskWright has is free.
- An intro video, a getting-started project full of sample tasks, and help pages that open in a browser.
- Account, team, calendar-sync, "copy link" and "e-mail tasks to Inbox" features. Tasks stay on the phone;
  TaskWright has no internet permission.
- AI assistants, productivity scores, streaks and karma. A to-do list shouldn't judge you.

## Not yet (on the way)

These are familiar and free in those apps, and planned for later TaskWright versions:

- Sections inside a list, and dragging tasks into your own order.
- Board and calendar layouts.
- Due times and reminders (the first version to ask for the Notifications permission), and repeating tasks.
- Labels and filters, comments on a task, typing dates in the title ("tomorrow"), and a home-screen widget.

## Versions

- **0.0.2:** tasks saved on the phone, Inbox and your own lists with colours, quick add, Today, Upcoming, Completed,
  task details with sub-tasks, swipe and long-press actions, sort, search, Trash. No permissions.
- **0.0.3:** checked against real screenshots: bottom bar, Display sheet, Upcoming week strip, task sheet,
  Priority 1 to 4, the date sheet with a calendar, Browse and Search pages. No permissions.
- **0.0.4:** fixes from daily use: dates move on at midnight, Back goes to Today before leaving, the Upcoming strip
  follows the list, firmer swipes, and clearer screen-reader labels. No permissions.
- **Later:** see "Not yet" above, plus a backup file and import from Todoist and TickTick exports.
