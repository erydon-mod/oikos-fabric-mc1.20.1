# ERYDON Oikos

The public repository is [erydon-mod/oikos](https://github.com/erydon-mod/oikos) on `main`. Keep personal details, private planning links, game instances and local build output out of Git. Use the project's GitHub no-reply identity for commits.

## Verification

- Read the current build settings and README before editing. Run `./gradlew check` on Java 17 for routine validation. Only package an installable JAR when requested.
- Edit the generators under `tools/` alongside their generated resources. For artwork or geometry changes, rebuild the affected previews and check both woods, both binding styles, connected runs and door poses.
- Preserve existing block IDs. Keep model selection in Synapheia and share baked geometry where possible. Test player clearance and swing direction when changing a door.

## Versions and changelog

Use three numeric version parts. Count an existing patch bump once when pushing new mod commits. Check the working tree and remote before a requested push.

For player-visible changes, update the **CL Oikos** tab in the Erydon workbook. Check the live headers and existing entries first. Amend a matching draft or add a new entry with the actual work date, a short title and two or three player-facing sentences. Preserve automatic numbering and dropdowns. Keep test versions in Draft and leave the launch date blank until confirmed. Verify the saved rows.
