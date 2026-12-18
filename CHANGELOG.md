# Changelog

What changes in the app with each OpenStore release, from release 26. The notes of the earlier releases are on [GitHub](https://github.com/PicciHud/openstore/releases); the changes from Droid-ify, with the affected files, are in [docs/CHANGES.md](docs/CHANGES.md).

## Unreleased

### New

- App names appear in bold in lists and app details. Settings have more space between titles and descriptions.
- Explore shows new apps from the last 30 days. Swipe past the last pair or tap See all for the full list. Both follow your category and repository filters. The full list groups apps by date and lets you search within new apps or show the oldest first.
- App and repository icons now share a rounded square shape. OpenStore extends the icon’s background where possible and gives transparent logos a matching backdrop. Missing icons show an Android symbol in your theme colors.
- On the app details screen, the chips below the title are centered when they fit. Longer rows still scroll sideways.
- Tap the moon or sun in Explore, Installed or Updates to switch between light and dark themes. To follow the system again, choose System in Settings.
- Explore filters now have a distinct colored icon for each category and a check mark on each selected choice. A red badge marks each active section. Opening a section or switching themes gives a light vibration.

### Fixed

- Favourites now shows the same version and icon as unfiltered Explore when several repositories offer an app. The list refreshes after a sync and keeps your saved order.

## v0.7.8-openstore.26

### New

- **Filters in Explore:** a button next to "Recently updated" opens a menu with categories, in 14 groups with icons, and repositories. You can combine one of each, also with a search. Reset removes both. It replaces the two chips.
- **Scroll to top** is now in Installed too.
- **Wavy progress bars** for downloads, installs and repository sync.
- **Check for updates** gives a light vibration.

### Fixed

- In landscape, Explore could not be scrolled from the top.
- The scroll-to-top arrow was sometimes missing after rotating the phone.
- The bottom bar disappeared in Updates when there were no updates.
- A sync of unknown size showed a bar stuck at 0%.
