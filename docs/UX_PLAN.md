# Redus Mobile UX Plan

Status: approved direction — developer-focused control panel with a polished mobile experience.

## Product principles

1. Projects and their data are persistent user assets, not transient screen state.
2. The interface must expose the supported hosting capabilities clearly: static sites, the embedded Rust API template, and SQLite.
3. Every important operation has a visible outcome: loading, success, failure, or confirmation.
4. Avoid destructive defaults. Never silently discard project metadata or database files.
5. Optimize for one-handed phone use without hiding technical details developers need.

## Information architecture

Use four primary destinations in the bottom navigation:

- **Home** — workspace summary, running services, recent activity, and quick actions.
- **Projects** — searchable project list and creation/import entry points.
- **Data** — SQLite databases, tables, SQL console, backups, and project/database links.
- **Settings** — LAN policy, engine diagnostics, storage, and app preferences.

Engine readiness and device diagnostics belong in Settings rather than occupying a top-level destination. Runtime controls remain available from project details.

## Screen specifications

### Home
- Header: Redus identity and a compact overall engine state.
- Two compact metrics: total projects and running services.
- Primary action: create or import a project.
- Running services list: project name, runtime, port, URL, and stop/open/copy actions.
- Recent activity with clear severity labels.
- Useful empty state that links directly to project creation.

### Projects
- Search and filter by runtime and running/stopped state.
- A clear project list with name, runtime, port, path/database summary, and status.
- A single create flow offering Static Website and Rust API.
- Import folder and clone repository as secondary actions.
- Avoid putting destructive actions beside the primary start action; place rename, configuration, and delete in a project overflow menu.

### Project details
- Identity and status at the top.
- Prominent Start or Stop action.
- URL row with copy and open actions when running.
- Sections: Overview, Logs, Configuration, and Files (where supported).
- Port, LAN exposure, and attached SQLite database settings.
- Delete requires a confirmation that clearly explains what happens to project files and databases.

### Data
- Database list with filename, size, table count, and linked-project indicator.
- Database details: tables, row counts, schema, and SQL console.
- Import/export and integrity-check actions.
- Warn before destructive SQL or database deletion.
- Clearly distinguish local SQLite databases from informational remote connection profiles.

### Settings
- Engine availability and version.
- LAN access default with a plain-language network warning.
- Default port and storage usage.
- Diagnostics and app information.
- Theme preference.

## Key user flows

### Create a project
1. Choose Static Website or Rust API.
2. Choose starter project, folder import, or repository clone where supported.
3. Enter name and port; choose or create a SQLite database for Rust API.
4. Review the destination and configuration.
5. Create and open the new project details screen.

### Start a project
1. Validate project files/database and port.
2. Start the matching native service.
3. Display the actual bound URL and running state.
4. Surface actionable errors without losing project configuration.

### Recover from unavailable project files
- Keep the project record visible.
- Mark its files as unavailable and explain the stored path.
- Never silently filter the project out of the list.
- Offer re-import/relink guidance; do not delete associated databases automatically.

## Visual direction

- Modern Android-native Compose components.
- Neutral surfaces, restrained indigo/blue accent, clear text hierarchy.
- Compact but breathable cards; consistent 8dp spacing rhythm.
- Strong contrast for status and destructive actions.
- Touch targets at least 48dp.
- Light and dark themes.
- Avoid oversized decorative hero panels, excessive gradients, icon-only controls, and duplicated actions.

## Reliability and acceptance criteria

- Project metadata survives normal process death and device restart.
- Existing SharedPreferences project data migrates to an atomic manifest.
- Failed or malformed manifest reads are visible and do not overwrite the original data.
- Missing project folders do not erase project records.
- SQLite files remain untouched by UI redesign work.
- Starting/stopping a service updates UI only after the native operation returns.
- Empty, loading, error, offline, and permission-denied states are designed explicitly.
- UI changes must not remove existing supported project, database, import/export, or hosting operations.

## Delivery sequence

1. Persistence recovery and migration.
2. Verify Android build and project lifecycle behaviour.
3. Implement the design system and bottom navigation.
4. Rebuild Home and Projects.
5. Add Project Details and move project-specific controls there.
6. Refine Data and Settings.
7. Test small screens, dark mode, process death, force-stop, and upgrade migration.
