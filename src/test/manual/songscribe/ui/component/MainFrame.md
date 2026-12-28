# Main Frame

Exercises: `MainFrame`, `OpenRequests`, `ScoreView`, `PrefsStore`, `EntryGesture`

## Files from the Finder

1. Opening two song files together from the Finder shows the first song, and then one alert that the other files were not opened.
2. Opening a damaged song file and a good one together from the Finder, with the damaged one first, keeps the song, and shows the alert about the file and then that alert.
3. Opening two song files together with an unsaved change, and choosing Cancel at the save question, keeps the song and shows no other alert.
11. Double-clicking a song file in the Finder while Song Settings is open leaves the dialog and the song as they are, and the file opens after Cancel.
12. With the startup action Open most recent, and then with Show file chooser, a double-click on a song that is not the most recent one, while the application is not running, shows that song, and no file dialog.

## Command line

4. Starting the application with the names of two song files shows the main window with the first song, and then one alert that the other files were not opened.
5. Starting the application with the names of a missing file and then two song files shows one alert that names the missing file, then the first song that exists, and then the alert that the other files were not opened.
6. Starting the application with the names of two missing files and one song file shows one alert that names both missing files, and then the song, and no other alert.
7. Starting the application with only the name of a missing file shows the alert about that file and no other alert.

## Preferences folder

8. Starting the application when the preferences folder does not exist and cannot be created shows one alert that names that folder, and then the main window.

## Title bar

9. On macOS, a song saved with the name `Song <draft>` shows that whole name in the title bar, before and after the first edit.

## Window icon

10. On Windows and Linux, the title bar and the task switcher show the SongScribe icon.

## Clicks after a file dialog

13. After a click enters a note, a double-click on Cancel in the Save As window, with that button over an empty place of the staff, closes the window and enters one note.
