# Release Procedure

## Official Releases

### Published Releases

Official listFix() releases can be found [Github releases](https://github.com/Borewit/listFix/releases).

### Versioning

Version policy is strongly inspired on [Semantic Versioning](https://semver.org/).

Given a version number _MAJOR_._MINOR_._PATCH_, increment the:
1. _MAJOR_:
   - Drastic changes in the application 
2. _MINOR_:
   - Enhancements (new features) without breaking backward compatibility
3. _PATCH_:
   - Bug fixes
   - Update software dependencies
   - Minor software improvements

The Release-Drafter bot derives the version of the next release from the labels of the merged Pull-Requests:
the label `enhancement` makes it a _MINOR_ release, otherwise it is a _PATCH_ release.
A _MAJOR_ release is not derived from a label.

### Implementation

Versions are assigned using [GitHub annotated tags](https://git-scm.com/book/en/v2/Git-Basics-Tagging), prefixed with a "v".
So version [2.5.1](https://github.com/Borewit/listFix/releases/tag/v2.5.1) is tagged as [`v2.5.1`](https://github.com/Borewit/listFix/releases/tag/v2.5.1).
The "v" prefix helps to semantically distinct version tags from other tags.
Using [`git describe`](https://git-scm.com/docs/git-describe) the build process incorporates the build version into the application.

### Building a release
The changelog and the version of the next release are drafted by the Release-Drafter bot, see [Changelog](#changelog).

1. Check the version of the [draft release](https://github.com/Borewit/listFix/releases).
   It follows from the labels of the merged Pull-Requests.
   To use another version, change the tag and the title of the draft just before the next step, as Release Drafter sets them again after each merge.
2. Run the [Release workflow](https://github.com/Borewit/listFix/actions/workflows/release.yml) on `main`.
   It builds the version of the draft release, and attaches the installers (`.exe` and `.msi`), the portable version and the fatJar.
   It replaces all files which are attached to the draft.
3. Check the draft release, and publish it.
   GitHub then creates the tag, on the commit which was built.

If something is merged between step 2 and 3, run the Release workflow again:
Release Drafter then adds the change to the changelog, while the attached files do not have it.

### Building a release by hand
These steps run on Windows, with JDK 17 and WiX Toolset 3, see [Build Windows installer](../README.md#build-windows-installer).
```shell
./gradlew :clean
./gradlew :jpackage :windowsPortableFolder :fatJar
```
Which will result in the installers `build/jpackage/listFix-<version>.exe` and `.msi`, the portable folder in `build/distributions/portable`, and the fatJar in `build/libs`.
Attach both installers to the GitHub release, and the portable folder and the fatJar each as a zip file, like `listFix-windows-binaries-v<version>.zip` and `fatJar-v<version>.zip`.

### Changelog
The release will contain a changelog, which will be automatically drafted by the Release-Drafter bot, using [rules defined in release-drafter.yml](../.github/release-drafter.yml).
These rules map [Git labels](https://github.com/Borewit/listFix/labels) assigned to Pull-Requests to following change categories:
- 🚀 Enhancements
- 🎨 Improvements
- ⚡ Performance
- 🐛 Bug Fixes
- 🔧 Under the hood

Some labels exclude the Pull-Request from the change-log, like:
- [internal](https://github.com/Borewit/listFix/labels/internal)
- [DevOps](https://github.com/Borewit/listFix/labels/DevOps)

These Pull-Request, did not change the distribution. [internal](https://github.com/Borewit/listFix/labels/internal) 
maybe used to resolve an issue which has not been formally released.

## Informal Releases
Informal releases may be found on Pull-Requests, with versions suffixed with a dash (`-`).
E.g.: `2.5.1-16` or `2.5.1-[PR12]-16`.
The number is the commit distance to the last formal release, the PR annotation is added manually to the installer
to identify the PR it belongs to.

