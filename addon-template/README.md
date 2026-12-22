# ThunderHack 26.2 Addon Template

A small Fabric client mod that registers one ThunderHack module and one chat command through the same `thunderhack` entrypoint used by the original client.

## Build

Use Java 25. From this repository, first build ThunderHack, then run:

```bash
./gradlew -p addon-template build
```

The template uses `build/libs/thunderhack-1.7.0-beta.18+mc26.2.jar` from the parent project as a compile-only API. To compile against a different local build:

```bash
./gradlew -p addon-template build -PthunderhackJar=/absolute/path/to/thunderhack.jar
```

The addon JAR is created in `addon-template/build/libs/`. Put that JAR next to ThunderHack and Fabric API in the instance's `mods` folder. Restart the game. The sample module appears as **AddonExample** in ClickGUI, the command is `.exampleaddon` (alias `.exaddon`), and the main menu's addon count increases.

## Customize

1. Change the mod ID, metadata and entrypoint class in `src/main/resources/fabric.mod.json`.
2. Implement `IAddon` and return your `Module`, `Command` and `HudElement` instances from its getters.
3. Set `getPackage()` to the package containing Orbit event subscribers so ThunderHack can register the event lambda factory.
4. Keep Minecraft, Fabric API and the ThunderHack API dependency aligned with the target client version.

Addons are ordinary Fabric mods loaded at game startup. This template does not support hot-loading or unloading addon JARs while the game is running. Only install addon JARs you trust.
