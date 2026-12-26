-- Keep this file as plain text. osascript writes the values of the variables back into a
-- compiled .scpt after each run, which leaves the worktree with an uncommitted change.

on run argv
	-- Expect the directory path as the first argument
	if (count of argv) is 0 then
		error "Usage: osascript this-script.applescript /path/to/project"
	end if

	set projectPath to item 1 of argv

	-- Remember which app was frontmost when the script was called. Keep its bundle identifier,
	-- because a process name can differ from the name of its app: the process of IntelliJ IDEA is
	-- "idea". For a name that matches no app, `tell application` opens a dialog and waits.
	tell application "System Events"
		set previousAppId to bundle identifier of first application process whose frontmost is true
	end tell

	-- Activate IntelliJ IDEA
	tell application "IntelliJ IDEA" to activate

	-- Give the app a moment to come to the front
	delay 0.5

	tell application "System Events"
		tell process "IntelliJ IDEA"
			set frontmost to true

			-- Look for a menu item in the Window menu whose title matches the path
			try
				set windowMenu to menu "Window" of menu bar 1
				set matchingItem to first menu item of windowMenu whose name ends with projectPath

				-- Select (click) the matching window item
				click matchingItem

				-- Small delay so the project becomes active
				delay 0.3

				-- Select "Close Project" from the File menu
				click menu item "Close Project" of menu "File" of menu bar 1

			on error
				-- Optional: you can uncomment the next line if you want feedback
				-- display dialog "No Window menu item found for: " & projectPath
			end try
		end tell
	end tell

	-- Return focus to the application that was running when the script started
	tell application id previousAppId to activate
end run
