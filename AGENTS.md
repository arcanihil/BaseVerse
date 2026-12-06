# BaseVerse Project Guidelines

## Build, Deploy & Git
- Build with JDK 21: `$env:JAVA_HOME = "C:\Users\Arcanihil\.jdks\jdk-21.0.6+7"; .\gradlew.bat build --no-daemon`.
- After a successful build, copy the output JAR to `D:\CurseForge\Instances\BaseTest\mods\` and remove older `baseverse-*.jar` files.
- Use GitHub Desktop's git (`C:\Users\Arcanihil\AppData\Local\GitHubDesktop\app-3.5.8\resources\app\git\cmd\git.exe`) for local commits and tags. **Never** run `git push` from shell.
- After completing any feature or fix, run the `release-manager` skill to bump `PATCH` (`X.Y.Z+1`) and update `RELEASE_NOTES.md` (only bump `MINOR` when the user explicitly requests it).

## Minecraft 1.21.1 Technical Guardrails
- **Lang JSON validation**: Whenever editing `ru_ru.json` or `en_us.json`, validate JSON syntax with PowerShell `ConvertFrom-Json` before building; a single syntax error causes Minecraft to ignore the whole file and show raw translation keys.
- **Screen Blur Fix**: In Minecraft 1.21.1 `Screen` subclasses, `super.render(...)` invokes `renderBackground(...)` and applies the menu blur shader over anything already drawn. Never draw custom panels before `super.render(...)` while also calling `renderBackground` manually; instead, draw custom panels inside an overridden `renderBackground(...)` after `super.renderBackground(...)`.
