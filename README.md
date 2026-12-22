## EN
# ThunderHack Revive

ThunderHack Recode port for Minecraft 26.2 and Fabric. This project is based on the GPL-3.0-licensed ThunderHack Recode source by Pan4ur and contributors, including 06ED. See [LICENSE](LICENSE) for the full license and attribution.

The current beta includes 229 modules. Download the latest version in dist/beta.{highest number}

## Build

Requirements: Java 25 and Fabric Loom's Gradle dependencies.

```bash
./gradlew build
```

The release JAR is written to `build/libs/`.

## Addon development

The Fabric `thunderhack` entrypoint loads third-party addons that implement `IAddon`. The [26.2 addon template](addon-template/README.md) includes a sample ClickGUI module and chat command. Build the client first, then run `./gradlew -p addon-template build`; place the resulting addon JAR beside ThunderHack in `mods` and restart the game.

## Feedback

Discord: **danyajojo**

Please open a GitHub issue for reproducible bugs and include the Minecraft log or crash report when possible.

## Port status

See [PORT_STATUS.md](PORT_STATUS.md) for the current port coverage and known limitations. The port is still in progress; module presence in the build does not mean every feature has been runtime-tested.

## RU
# ThunderHack Revive
Порт чита thunderhack-recode на версию майнкрафта 26.2 с модлоадером фабрик. Этот проект использует лицензированный с помощью с лицензии GPL-3.0 сурс thunderhack recode от pan4ur'а и контрибьюторов и т.д. и т.п. 
Текущая бета-версия включает в себя 229 модулей/функций. Скачать версию можно в /dist/beta.{Самая большая цифра XD}

## Сборка .jar файла
Зависимости/требования: 26 джава и требования fabric loom для gradle.

```bash
./gradlew build
```

Рилиз .jar файла сохраняется по путю `build/libs/`.

## Создание аддонов

Поддерживается Fabric entrypoint `thunderhack` и интерфейс `IAddon`, как в оригинале. В [шаблоне под 26.2](addon-template/README.md) есть пример модуля для ClickGUI и чат-команды. Сначала соберите клиент, затем выполните `./gradlew -p addon-template build`. Полученный JAR положите рядом с ThunderHack в `mods` и перезапустите игру.

## Поддержка

Discord: **danyajojo**

Пишите свои проблемы с читом в github issues,буду чекать и фиксить по возможности




Co-authored-by: Codex <noreply@openai.com>
