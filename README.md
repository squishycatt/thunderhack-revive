# ThunderHack Revive

ThunderHack Recode port for Minecraft 26.2 and Fabric. This project is based on the GPL-3.0-licensed ThunderHack Recode source by Pan4ur and contributors, including 06ED. See [LICENSE](LICENSE) for the full license and attribution.

The current beta includes 221 modules. [Download the beta.2 JAR](dist/beta.2/thunderhack-1.7.0-beta.2%2Bmc26.2.jar) or [view the release files and checksums](dist/beta.2/).

## Build

Requirements: Java 25 and Fabric Loom's Gradle dependencies.

```bash
./gradlew build
```

The release JAR is written to `build/libs/`.

## Feedback

Discord: **danyajojo**

Please open a GitHub issue for reproducible bugs and include the Minecraft log or crash report when possible.

## Port status

See [PORT_STATUS.md](PORT_STATUS.md) for the current port coverage and known limitations. The port is still in progress; module presence in the build does not mean every feature has been runtime-tested.
