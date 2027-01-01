## EN
# ThunderHack Revive

ThunderHack Recode port for Minecraft 26.2 and Fabric. This project is based on the GPL-3.0-licensed ThunderHack Recode source by Pan4ur and contributors, including 06ED. See [LICENSE](LICENSE) for the full license and attribution.

[Download beta.44 for Fabric 26.2](https://github.com/squishycatt/thunderhack-revive/releases/tag/v1.7.0-beta.44%2Bmc26.2) · [Classic ClickGUI](dist/beta.35/ClickGUI.png) · [MaceAura settings](dist/beta.35/MaceAura.png)

Beta.47 replaces AutoTotem with [Meteor Client’s AutoTotem](https://github.com/MeteorDevelopment/meteor-client/tree/d55aa7ab3a5f44d4d2d150abc4af78d5ae8ffda7): Smart/Strict, delay, health, elytra, fall and explosion checks. Copyright (c) Meteor Development, GPL-3.0. No external Meteor installation required.

Beta.44 runs ElytraFly (Elytra+ → FlightMode), NoSlow, MultiTask and NoFall directly in Revive. Configure them in ClickGUI. NoSlow’s Meteor mode works without Meteor Client.

Adapted from [Meteor Client](https://github.com/MeteorDevelopment/meteor-client/tree/2385f7b4bb9de1a698b4503254bd32f30fd7a87d) for Fabric 26.2. Copyright (c) Meteor Development, GPL-3.0.

Beta.42 improves NoFall in Items mode. Carry a water bucket or cobweb. Enable Inventory to use supplies outside your hotbar. Strafe now yields to ElytraTarget and aerial attacks.

Beta.41 adds a ping-aware AutoCrystal profile for 6b6t.org. Select Auto, On or Off under Main → 6b6tHvH.

Beta.40 improves Aura target selection, visibility checks and weapon switching.

Beta.39 improves MaceAura, SpearAura, AutoCrystal and ElytraTarget. Enable GroundStab in SpearAura’s Normal mode to attack from the ground.

Beta.38 fixes a startup crash with Meteor Client. ExtraTab now preserves Meteor’s player limit when disabled.

Beta.37 includes 235 registered modules. SpearAura joins MaceAura with the same target locking, filters and automatic elytra approach, but strikes with any spear; the spear's 2–4.5 block piercing range is respected. The classic ClickGUI and MapArt remain.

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

[Скачать beta.44 для Fabric 26.2](https://github.com/squishycatt/thunderhack-revive/releases/tag/v1.7.0-beta.44%2Bmc26.2) · [Классический ClickGUI](dist/beta.35/ClickGUI.png) · [Настройки MaceAura](dist/beta.35/MaceAura.png)

В beta.44 ElytraFly (Elytra+ → FlightMode), NoSlow, MultiTask и NoFall встроены в Revive и настраиваются в ClickGUI. Даже режим Meteor в NoSlow работает без установки Meteor Client.

В beta.42 доработан NoFall в режиме Items. Возьмите ведро воды или паутину. Включите Inventory, чтобы брать предметы из основного инвентаря. Strafe больше не мешает ElytraTarget и воздушным атакам.

В beta.41 добавлен профиль AutoCrystal для 6b6t.org с учётом пинга. Управление в Main → 6b6tHvH.

В beta.40 улучшены выбор цели, проверка видимости и смена оружия в Aura.

В beta.39 улучшены MaceAura, SpearAura, AutoCrystal и ElytraTarget. Для ударов копьём с земли включите GroundStab в режиме Normal.

В beta.38 исправлен вылет при запуске с Meteor Client. Выключенный ExtraTab сохраняет лимит игроков Meteor.

В beta.37 зарегистрировано 235 модулей. SpearAura добавляет копейный вариант MaceAura с той же фиксацией цели, фильтрами и автоматическим элитра-заходом. Учтена piercing-механика копья и его дальность 2–4.5 блока. Классический ClickGUI и MapArt сохранены.

## Сборка .jar файла
Для сборки нужны Java 25 и зависимости Fabric Loom.

```bash
./gradlew build
```

Готовый JAR сохраняется в `build/libs/`.

## Создание аддонов

Поддерживается Fabric entrypoint `thunderhack` и интерфейс `IAddon`, как в оригинале. В [шаблоне под 26.2](addon-template/README.md) есть пример модуля для ClickGUI и чат-команды. Сначала соберите клиент, затем выполните `./gradlew -p addon-template build`. Полученный JAR положите рядом с ThunderHack в `mods` и перезапустите игру.

## Поддержка

Discord: **danyajojo**

Пишите свои проблемы с читом в github issues,буду чекать и фиксить по возможности




Co-authored-by: Codex <noreply@openai.com>
