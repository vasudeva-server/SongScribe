# Main Frame

Exercises: `MainFrame`, `ScoreView`, `PrefsStore`

## Files from the Finder

1. Opening two song files together from the Finder shows the first song, and then one alert that the other files were not opened.
2. Opening a damaged song file and a good one together from the Finder, with the damaged one first, keeps the song, and shows the alert about the file and then that alert.
3. Opening two song files together with an unsaved change, and choosing Cancel at the save question, keeps the song and shows no other alert.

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
