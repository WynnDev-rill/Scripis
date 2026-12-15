# Scripis

Scripis is a native Android ZIP library for Mobile Legends. The UI uses Kotlin, Jetpack Compose, and Material 3. The archive parser, Activity integration, and Shizuku/iAdb service use Java. User-facing text is in Indonesian.

## Working in this repository

- Use the existing checkout. In Codex Cloud, tasks already run in isolated environments. Create a Git worktree only when explicitly requested.
- Start with [.agents/skills/ponytail/SKILL.md](.agents/skills/ponytail/SKILL.md) in **full** mode. Apply **ultra** when requested. Use existing platform facilities or maintained dependencies before adding a subsystem.
- For Android UI work, read [.agents/skills/ui-ux-pro-max/SKILL.md](.agents/skills/ui-ux-pro-max/SKILL.md) and [Scripis's design system](design-system/scripis/MASTER.md). Preserve both installed skills and their upstream licenses.
- On this Cloud machine, the JDK is staged at `/workspace/android-tools/jdk` and Android SDK at `/workspace/android-sdk`. Set `JAVA_HOME` and `ANDROID_HOME` to these paths when they exist.
- Run `./gradlew :app:assembleRelease :app:lintRelease :app:testReleaseUnitTest` with a JDK 17+ and Android SDK 35. See README for signing and device validation.

## Boundaries

- Open a user-selected ZIP through Android Storage Access Framework. Never write to the selected URI. Persist the validated copy privately, and preserve every payload byte.
- Accept only documented layouts. Add real ZIP fixtures or equivalent synthetic path manifests when extending recognition. Reject unsafe paths and conflicting file/folder names.
- Pass package and history data only via file descriptors to the selected Shizuku or iAdb user service. Gate iAdb and its provider on API 30+. Keep the destination fixed and derived from the calling Android user. Retain preflight validation, scoped writes, and rollback behavior.
- Keep application ID `dev.scripis` and the release signing certificate stable. Increment versionCode for every published APK, and match versionName to the GitHub Release tag.
- Increment the patch version for each release. After patch 9 increment the minor version and reset patch to 0 (1.5.9 → 1.6.0).
- Keep signed APKs and checksums from v1.6.4 onward in GitHub Releases and on the downloads branch. Append new versions without restoring older binaries.
- Keep sample scripts, private keys, and passwords outside Git. Publish releases and push branches only when authorized.

## Vendored skills

- Ponytail by DietrichGebert, commit `14f133a35df6c6e629faaec19135c0aa79d05665`.
- UI UX Pro Max by nextlevelbuilder, commit `95b29e8302d486bb41278b3e0d3602637d7e059a`.
