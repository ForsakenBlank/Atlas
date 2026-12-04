# Changelog

## 1.0.7

**Update both the phone and the PC.**

* **Sync saves on the PC again**: syncing anything but tracker logs could fail with "The PC couldn't save what the
  phone sent (Error code: ...)". Saving a synced row no longer depends on reading SQLite's error text to tell a new
  row from one that is already there, and a link to a row (a folder, subject or account) is only used once that row
  is really on the device.
* **One bad row no longer stops the sync**: everything that can be saved is saved. Anything that can't is named at
  the end with the reason in words, like `note "Shopping": something it belongs to isn't on this device`, and it is
  offered again next sync.

## 1.0.6

* **Updating on Linux works again**: Update in Settings → About failed with "Cannot run program "sh" ... Failed to
  exec spawn helper". Atlas moved its own folder aside before starting the helper that restarts it, and Java needs a
  file from that folder to start anything. The helper now starts first and swaps the folders once Atlas has closed.
  Versions before this one can't update themselves on Linux, so get this one by hand (Linux steps in the README), after that
  updates work from inside Atlas.

## 1.0.5

**Update both the phone and the PC.**

* **Sync works like Prism now**: the PC hosts ("Let a phone connect" on the PC's Sync page) and the phone connects.
  The phone no longer has a hosting switch. Each device remembers where it was up to with the other, so only what
  changed since the last sync is listed, under "From the PC to this phone" and "From this phone to the PC", in
  groups you can tick, untick or open with Show. There is no "needs a decision" step any more: something changed on
  both shows up both ways with the newer one ticked, and ticking one unticks the other. An unticked change is skipped
  for good, while something new that was unticked is offered again next time. Deleting something on one device
  deletes it on the other, unless it was changed there since. Leaving the Sync page no longer stops a sync.
* **Compare trackers**: on a tracker's chart tap Compare and pick other trackers to draw their lines on top, each in
  its own colour with a key underneath. Each line has its own scale so trends line up; turn on Same scale to compare
  amounts.
* **Average lines**: tap Average on a chart to show each point as the average of the last few days, months or years,
  and drag the slider to choose how many (2 to 30).
* **Archive trackers**: archive a tracker from its ⋮ menu or by selecting it on Track. It leaves Home, Track, Habits
  and Insights and isn't tracked any more, but its history stays and its charts cover just the days it was tracked.
  Archived trackers are listed at the bottom of Track and stay there until you unarchive or delete them. They still
  show on the calendar on the days they were tracked.
* **Faster tracker history**: the list of logs under a tracker's chart loads more as you scroll instead of stopping
  at 200.

## 1.0.4

* **Sync fix**: syncing no longer fails with "couldn't save what the other device sent (Error code: 19...)" after
  something was deleted on one device and made again with the same name. Update both devices to get the fix, it
  applies on whichever one is hosting.
* If the device connecting can't save something it now says so in a full sentence, not just "Error code".

## 1.0.3

* **Tracker charts**: pick bars or a line, group by day, month or year, and tap the chart for one day's or month's
  number. Go back to any earlier week, month or year with the arrows. Month and Year now mean a calendar month and year
  instead of the last 30 and 365 days.
* **Timer averages**: trackers show the average a day, and over longer stretches a month and a year, next to the total.
* **Explorer**: hold an item (or press the tick button) to select several, then move, colour or trash them together.
  There is a search box for the folder, sort and list or tile buttons at the top, a ⋮ button on each item, and the
  move list shows each folder's full path.
* **Markdown notes**: choose plain text or markdown when you make a note, and turn a note either way from its menu.
  Markdown has a formatting bar (bold, italic, underline, strikethrough, highlight, headings, lists, checklists,
  quotes, code, links, lines and tables), shows the formatting as you type and has a preview with tickable checklists.
  Pick the font, size and line spacing from the Aa button on any note.
* **Calendar**: events over several days now show as one bar across those days. Deleting a repeating event asks whether
  you mean only this date, this one and later ones, or all of them, and a skipped date can be put back. You can also
  swipe between months, tap the month name to jump to any month and duplicate an event.

## 1.0.2

* **Sync says what went wrong**: when one device can't save what the other sent, both now show the reason instead
  of a bare "Error code", and the PC no longer stays stuck on "Saving what phone sent".
* **Fix**: the Home button works again when Sync, Settings or another page is open on top of Home.

## 1.0.1

* **Sync tells you why it can't connect**: no answer (the PC's firewall is probably blocking port 47830, with the
  command to allow it), refused (Atlas isn't hosting there) or not an address.
* When a Linux PC starts hosting with ufw or firewalld on, it shows the command to let the phone in.
* The releases page only has real versions now.

## 1.0.0

**On your phone tap `atlas.apk`. On Windows get the zip and run `Atlas.exe`. On Linux get the tar.gz, unpack it and run
`Atlas/bin/Atlas`, or run `install.sh` inside it to add Atlas to your app launcher.** Updating keeps your data.

New since the last build:

* **Updates inside Atlas**: Settings → About lists every version with what changed and a button to Update,
  Reinstall or Downgrade. On the PC it downloads the new version, swaps it in and restarts. On the phone it downloads
  the APK and opens Android's installer (Android can not go back to an older version without uninstalling, so the
  list explains how). A few seconds after opening, Atlas also tells you when a new version is out.
* **New app icon**: the route design in Dark, Ink, Light and Sand. Settings → Appearance → App icon shows all four;
  on the phone it changes the home screen icon, on the PC the window and taskbar icon.
* **Icon style**: outlined, rounded, sharp, filled or two tone icons across the whole app (Settings → Appearance).
* **Glass cards**: a see-through card style with a thin light edge.
* **Caelestia look**: one tap for the Caelestia theme, glass cards, round corners, a floating bar and push
  transitions (Settings → Appearance).
* **Eight new themes**: Caelestia, Catppuccin Mocha, Catppuccin Latte, Tokyo Night, Gruvbox, Rosé Pine, Everforest
  and Material You (25 built in now).
* **Follow Luminescent's theme**: after a sync with Luminescent, Atlas switches to the theme Luminescent is using.
  Luminescent 1.4 also shows your Atlas events and tasks on its Calendar page with notifications on the PC.

Also in 1.0 (from the 0.5 builds): the Windows and Linux app, Wi-Fi sync between your devices and with
Luminescent, Journal, Habits, Insights, the home screen widget, app shortcuts and the focus tile.
