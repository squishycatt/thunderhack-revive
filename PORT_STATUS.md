# ThunderHack-Recode для Fabric 26.2

20 декабря 2026 года. Неофициальная бета на основе Pan4ur/ThunderHack-Recode, ревизия 49c76bc для Minecraft 1.21. Для запуска нужны Minecraft Java 26.2, Java 25, Fabric Loader 0.20.1 и Fabric API 0.161.1+26.2. В мире клавиша ClickGUI — P.

## Перенос

В ModuleManager теперь зарегистрировано 218 из 230 записей, включая HUD. К прежним 216 добавлены `Shaders` и `WorldTweaks`. Список классов — в `modules.txt`.

`WorldTweaks` поддерживает локальное время и цвет неба. Цвет тумана из прежнего модуля пока не подключён к новому рендереру. `Shaders` использует стандартный контур Minecraft для игроков, друзей, себя и кристаллов. Старые Smoke, Gradient, Snow и Fade эффекты из 1.21 не перенесены.

Остаются 12 отсутствующих записей: AutoAuth, BowPop, Chams, ChorusExploit, EbatteSratte, NoCommentExploit, NoServerRotate, PacketFly, Regen, Spammer, UnHook, Velocity. Регистрация остальных модулей не подтверждает работу каждой настройки. По отдельности все функции и сетевую игру не проверяли.

## Проверки

`./gradlew --offline --max-workers=2 build` прошёл. `tools/check-jar.py` подтверждает, что JAR содержит все 218 зарегистрированных модульных классов, Fabric metadata, ClickGUI и классы из mixin-конфигурации.

Обновлённый JAR запустился в одиночном мире на X11 с Sodium и Sodium Extra. Исправлены двойная инициализация окон ClickGUI и Scissor-область настроек, выходившая за нижнюю границу кадра и вызывавшая Render Frame crash. Проверены открытие ClickGUI, списки модулей и раскрытие параметров в длинной категории. Меню оставалось открытым без Scissor-ошибки в течение повторного наблюдения. Новые эффекты Shaders и WorldTweaks визуально отдельно не проверялись.

После нового отчёта о торможениях границы Scissor дополнительно ограничены размерами GUI экрана; строки и настройки полностью вне видимой области пропускаются при отрисовке. Сборка и проверка состава JAR прошли. На приложенном оборудовании (i5-4200M и Intel HD 4600) новую сборку в игре отдельно не замерял.

Панели ClickGUI больше не используют общий размытый стиль HudEditor и его тени; для них добавлена плоская отрисовка. Элементы настроек за пределами видимой области прокрутки теперь не отправляются в рендер. Эти изменения нацелены на сильное падение FPS при открытии меню; замер на реальном клиенте пока не выполнен.

Сравнение с исходной ревизией `49c76bc` выявило основной регресс переноса в `FontRenderer`: исходник собирал глифы строки в один буфер на текстурный атлас, а версия 26.2 создавала отдельный GUI render state на каждый глиф. Теперь глифы одной строки и атласа снова отправляются одной пачкой. Это сокращает число состояний отрисовки примерно с числа букв до числа используемых атласов на строку. Сборка прошла; замер FPS в игровом клиенте после исправления не выполнялся.

Свежий клиентский лог показал повторный Render Frame crash с `Scissor at 180, 930 ...` при работе ClickGUI. Найдена причина: CPU-side scissor stack порта хранил прямоугольники без пересечения с границами окна, хотя передача через обычный API GUI уже ограничивалась. Теперь обрезанная область в стеке GUI-элементов тоже пересекается с экраном перед сохранением. Исправление собрано, JAR проверен; закрытие меню в клиенте после этого изменения пока не прогонялось.

Проверка дат и SHA-256 показала, что профиль ElyPrism всё ещё запускал более старый JAR, не содержавший последнее исправление scissor stack. Свежая сборка установлена в профиль; старый файл сохранён рядом как `.before-scissor-fix`. Хеш установленного JAR совпадает со свежей сборкой.

Проверены все 73 PNG-ресурса текстур: ошибок декодирования нет. У TargetESP `ThunderHackV2` и ещё нескольких старых спрайтов чёрная подложка является частью исходного изображения и должна исчезать через аддитивное смешивание. При переносе `WorldBatch` использовал обычное alpha blending. Для восьми встроенных additive-спрайтов восстановлен additive render type; исходные PNG не менялись. Сборка прошла, визуальный игровой тест этих эффектов не проводился.

## ClickGUI без размытия

По запросу отключено размытие фона и декоративные размытые тени во всех элементах ClickGUI. Удалён переключатель Blur. Проверено на Fabric 26.2 с Sodium и Sodium Extra: меню открылось, параметры модуля раскрылись, Scissor-ошибка не возникла.

## Оптимизация

Убраны Stream pipeline при обходе модулей на каждом тике и кадре, а высота списка категории ClickGUI теперь обходится один раз за кадр вместо нескольких. Ранее по запросу также отключены размытие фона и размытые тени ClickGUI. Сборка прошла, проверка JAR подтвердила 218 классов модулей. Специализированный профайлинг на машине пользователя не проводился.

Дополнительно оптимизирован модуль `Trajectories`: список потенциальных целей и их AABB собирается один раз на кадр вне симуляции до 300 точек полёта, только в радиусе 64 блоков. В проверке столкновений убраны временные AABB. Эти изменения уменьшают многократный обход мира и давление на сборщик мусора, когда модуль включён.

Дополнительно убраны повторные обходы сущностей в траекториях `PearlChaser` и `LegitHelper`: bounding box целей формируются перед расчётом траектории и используются на всех шагах. В `Trails` один raycast на шаг вместо трёх одинаковых вызовов. Попытка убрать обычный render pass отменена, так как он нужен для линий с проверкой глубины. Сборка прошла после отмены этого изменения.

Оригинальный экран `ThunderGui` зарегистрирован в категории Client. Для прямого доступа ему назначена клавиша Right Shift, компактный ClickGUI остаётся на P. Сборка с этим сочетанием прошла; клавишу Right Shift отдельно в игре не проверял.


## Исправление входа на play.6b6t.org

По приложенному клиентскому логу подключение к серверу проходило успешно, затем клиент падал в `Aura.onUpdate`: `RemotePlayer` приводился к `IOtherClientPlayerEntity`, хотя mixin этого порта не добавляет интерфейс удалённым игрокам. Исправлена проверка в `Aura.resolvePlayers()` и `Aura.restorePlayers()`: резолвер вызывается только для объектов, действительно реализующих интерфейс. Это устраняет ClassCastException. Сам resolver для обычных удалённых игроков пока пропускается, потому что соответствующий mixin отсутствует. Сборка прошла, проверка JAR подтвердила 218 классов модулей. Подключение к серверу после изменения в игре ещё не проверялось.


## Вылет после выключения NameTags

В логе от 20 декабря 21:54 причина оказалась не в NameTags: клиент падал в `Trails.onUpdate()` с `ClassCastException`, потому что `LocalPlayer` и другие Entity приводились к `IEntity`, но mixin `MixinEntity` отсутствовал в активной конфигурации. Это также могло ломать режимы Speed, использующие тот же интерфейс. Добавлен минимальный `MixinEntity`, реализующий хранилище trail-данных и позицию под сущностью, и зарегистрирован в `thunderhack.mixins.json`. Сборка прошла; проверка JAR подтвердила 218 классов модулей. Запуск в клиенте и повторное включение/выключение NameTags после исправления не проверялись.

## Полная статическая сверка модулей и mixin (20 декабря 2026)

Сверен зарегистрированный список ModuleManager порта с локальным checkout исходника 1.21: в оригинале 230 регистраций, в порте 218. У всех 218 регистраций есть исходный Java-класс и скомпилированный класс в release JAR. Не перенесены 12 оригинальных модулей: `AutoAuth`, `BowPop`, `Chams`, `ChorusExploit`, `EbatteSratte`, `NoCommentExploit`, `NoServerRotate`, `PacketFly`, `Regen`, `Spammer`, `UnHook`, `Velocity`. Поэтому полноту набора модулей подтвердить нельзя.

В release JAR проверены целостность ZIP, metadata версии Minecraft 26.2, entrypoint, ClickGUI, access widener и наличие всех 29 объявленных client mixin/accessor-классов. Проверка связала каждую из 218 регистраций с class-файлом в JAR. Для ранее замеченного `IEntity` добавлен и объявлен `MixinEntity`; он содержит список trail-данных и реализует метод позиции для Speed. Полная runtime-валидация mixin-инъекций не состоялась: `runClient --offline` не смог скачать game assets; обычный `runClient` завис на `downloadAssets` без перехода к старту клиента и был остановлен. Успешная компиляция доказывает корректность Java-ссылок, но не поведение каждого модуля в игре.

Статический поиск TODO/FIXME в модулях обнаружил незавершённые пометки в `Windows`, `NoSlow`, `Skeleton`, `Aura`, `AutoCrystal`, `AutoLeave` и `PearlChaser`. Это дополнительно показывает, что сборка и статическая сверка не равны полной проверке поведения всех модулей. Для полного подтверждения нужны перенос 12 отсутствующих модулей и игровые сценарии для модулей, mixin-зависимостей и визуальных эффектов.

## ThunderHack Revive branding and startup menu

The existing `MainMenuScreen` was not connected to the client title screen. Added `MixinTitleScreen` to route the vanilla title screen into the custom menu, retaining its explicit back-to-vanilla action. Reworked the menu spacing to fit the title, buttons and footer on common 854×480 scale; the title now reads `THUNDERHACK-REVIVE`, the footer lists Discord feedback contact `danyajojo`, and Fabric metadata now identifies the mod as ThunderHack Revive. Launch smoke check reached Minecraft's resource reload with all 218 modules initialized and no mixin error in the captured startup output; window visibility was unavailable to the UI inspector, so visual layout and menu interactions remain unconfirmed.

## Aura, NoSlow and AutoCrystal review

Compared these module sources with the local 1.21 checkout and checked their current call sites. NoSlow retains its food, shield, projectile and hand filters and applies the Matrix3 input adjustment through the 26.2 input API. Aura's packet interception now targets `ServerboundInteractPacket`, which is the interaction-only packet in 26.2; attacks use the separate `ServerboundAttackPacket`, so Aura does not cancel its own attacks. Remote-player resolver modes remain guarded and skip players until a compatible 26.2 interpolation-history mixin is implemented; the old 1.21 mixin refers to interpolation fields removed in 26.2. AutoCrystal uses the new `ServerboundAttackPacket` for crystal attacks and compiles against the current placement/container APIs. Restored the original IDPredict setting using 26.2 spawn entity IDs and `ServerboundAttackPacket(int)`; the old reflective packet mutation is gone. IDPredict behavior was not verified against a server. Functional combat behavior for Aura, NoSlow and AutoCrystal was not verified in multiplayer.

## 1.7.0-beta.2 for Fabric 26.2

The registry grows from 218 to 221 of the original 230 modules. Chams tints the submitted player and crystal models using the 26.2 renderer. Player textures can be kept or replaced by a flat color. Friends can use their own color. The legacy hand tint, crystal styles, bob control and blend settings are not included.

NoServerRotate preserves the local camera angle after Minecraft applies and acknowledges the teleport. AutoAuth recognizes system prompts with a `/login <password>` or `/register <password> <password>` form, including their short aliases. Configure `THUNDERHACK_AUTH_SERVER` and `THUNDERHACK_AUTH_PASSWORD` in the launcher environment and enable the module. The server address must match the one in the server entry exactly. Registration is opt-in. Credentials are excluded from the mod's settings and logs.

This release intentionally excludes `BowPop`, `ChorusExploit`, `EbatteSratte`, `NoCommentExploit`, `PacketFly`, `Regen`, `Spammer`, `UnHook` and `Velocity`. The remaining legacy source files for UnHook and Velocity and the two accessors used only by Velocity were removed from the current source tree.

The startup menu and credits now use a flat gradient. The first client run exposed a crash when the loading overlay and the menu both requested blur in the same frame. Older settings files now retain defaults for missing keys.

On Java 25 with Fabric Loader 0.20.1, the isolated client test opened the custom menu, entered a disposable single-player world, rendered tinted player and crystal models, preserved camera angles across a teleport and turned off Chams, NoServerRotate, AutoAuth and Trails without a crash. AutoAuth was exercised without credentials. Authentication on a server was not tested.
