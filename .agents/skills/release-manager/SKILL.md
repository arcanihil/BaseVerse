---
name: release-manager
description: >-
  Manages BaseVerse mod versioning (X.Y.Z), updates gradle.properties and RELEASE_NOTES.md,
  builds with JDK 21, deploys the JAR to BaseTest\mods, and creates local git commits and v* tags.
  Use after completing any feature or fix in d:\BaseVerse.
---

# BaseVerse Release Manager

Follow these steps after completing any code, resource, or lore change in `d:\BaseVerse`:

1. Read `mod_version` from `d:\BaseVerse\gradle.properties` (`MAJOR.MINOR.PATCH`, e.g. `0.2.0`).
2. Compute the next version:
   - Keep `MAJOR.MINOR` unchanged unless the user explicitly asks to bump `MINOR` (or `MAJOR`).
   - Increment `PATCH` by `+1` (`0.2.0` -> `0.2.1` -> `0.2.2`).
   - If the user asks to bump `MINOR`, increment `MINOR` by `+1` and reset `PATCH` to `0`.
3. Update `mod_version=<new_version>` in `d:\BaseVerse\gradle.properties`.
4. Overwrite `d:\BaseVerse\RELEASE_NOTES.md` so it contains **only** the concise Russian release notes for the current release under `## BaseVerse v<new_version>` (do NOT keep previous versions in `RELEASE_NOTES.md`, because GitHub Actions uses the entire file as the release body).
5. Build the mod:
   ```powershell
   $env:JAVA_HOME = "C:\Users\Arcanihil\.jdks\jdk-21.0.6+7"; .\gradlew.bat build --no-daemon
   ```
6. Deploy to the test instance:
   - Remove older `D:\CurseForge\Instances\BaseTest\mods\baseverse-*.jar`.
   - Copy `d:\BaseVerse\build\libs\baseverse-<new_version>.jar` to `D:\CurseForge\Instances\BaseTest\mods\`.
7. Commit and tag locally (NEVER run `git push` from shell):
   ```powershell
   $git = "C:\Users\Arcanihil\AppData\Local\GitHubDesktop\app-3.5.8\resources\app\git\cmd\git.exe"
   & $git add -A
   & $git commit -m "Release v<new_version>"
   & $git tag -a "v<new_version>" -m "BaseVerse v<new_version>"
   ```
