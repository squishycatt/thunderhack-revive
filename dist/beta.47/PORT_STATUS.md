# ThunderHack-Recode для Fabric 26.2

20 декабря 2026 года. Неофициальная бета на основе Pan4ur/ThunderHack-Recode, ревизия 49c76bc для Minecraft 1.21. Для запуска нужны Minecraft Java 26.2, Java 25, Fabric Loader 0.20.1 и Fabric API 0.161.1+26.2. В мире клавиша ClickGUI — P.

## 1.7.0-beta.47 — AutoTotem из Meteor Client

Полностью заменена прежняя логика AutoTotem на [Meteor Client (d55aa7ab)](https://github.com/MeteorDevelopment/meteor-client/tree/d55aa7ab3a5f44d4d2d150abc4af78d5ae8ffda7). Copyright (c) Meteor Development, GPL-3.0. Отдельная установка Meteor не нужна. Функции: Smart/Strict, Delay (0–200 тиков в ползунке Revive, по умолчанию 0), Health (по умолчанию 10 HP), Elytra, Fall, Explosion. Перенесён расчёт максимального риска от кристаллов, атак игроков, взрыва кроватей и падения; учитываются броня, сопротивление, зачарования и поглощение. Сохраняется выбранный слот, перенос работает в меню инвентаря с пустым курсором. Старые режимы Matrix/Default и RcGap удалены; старый Mode в конфиге при загрузке заменяется Smart. AutoGApple больше не зависит от удалённого RcGap, при интеграции учитывает блокировку тотема. Название AutoTotem сохранено для бинда.

Сборка Gradle офлайн и проверка JAR пройдены (235 классов модулей). Локальный Fabric Client GameTest: Smart оставляет щит при безопасном здоровье, Strict экипирует тотем из хотбара и сохраняет щит, после настоящего срабатывания тотема следующий тотем подставляется из инвентаря, счётчик корректен, Smart реагирует на низкое здоровье и близкий кристалл. Тест: `REVIVE_TOTEM_ONLY=1 REVIVE_OFFLINE=1 tools/visual-test/run`. Остальные ветки риска и работа на 6b6t в этом тесте не проверялись.

## 1.7.0-beta.46 — ElytraTarget: самостоятельный полёт и обычная атака

- `AutoTakeoff`, `AutoAttack`, `AutoWeapon`: при включении ElytraTarget выбирает ближайшую допустимую цель, фиксирует её и при необходимости выбирает меч или топор из хотбара. Для взлёта нужны надетые элитры и обычные ракеты, `AutoFirework` должен быть включён.
- Встроенная атака использует обычное действие Minecraft, проверяет дальность, видимость и перезарядку. Не нужен отдельный Aura. `AutoAttack=false` возвращает режим сопровождения без встроенных ударов; `AutoTakeoff=false` отключает самостоятельный взлёт. При включённых MaceAura/SpearAura во время их полёта ElytraTarget уступает управление; внешний Elytra+/Recast не используется для самостоятельного взлёта.
- Фильтры игроков, друзей и союзников сохранены. Фиксация цели не сбрасывается только из-за поворота камеры или краткого hurtTime. При смене мира/игрока, открытии интерфейса, приседании или отключении состояние очищается, исходный слот возвращается, если его не изменил сам игрок.
- В локальном мире Fabric 26.2 подтверждены выбор ближайшего кадавра, сохранение цели после появления более близкого моба, самостоятельный взлёт с земли, расход одной ракеты, добивание кадавра с 5 HP и возврат прежнего слота. Повторный локальный прогон MaceAura, SpearAura, AutoCrystal и AutoCrystalBase тоже завершился успешно. Это не гарантия убийства противника с бронёй или работы на 6b6t. Повторить: `REVIVE_ELYTRA_ONLY=1 REVIVE_OFFLINE=1 tools/visual-test/run`.

## 1.7.0-beta.45 — устойчивость MaceAura, SpearAura и AutoCrystal

- MaceAura и SpearAura сбрасывают состояние полёта, цели и задержки при смене игрока или мира. Смена игрока больше не восстанавливает экипировку из предыдущей сессии.
- SpearAura: повторные события Sync в пределах одного игрового тика не засчитываются как разные тики наведения; задержка GroundStab сбрасывается при респавне.
- AutoCrystal: запись точек отрисовки пропускается при выключенном Render, старые точки удаляются на тике. Расчёт поворота безопасно прекращается без игрока или мира.
- AutoCrystalBase: защита друзей использует урон по каждому другу, без личных исключений. План очищается после смены игрока, мира, цели или отключения; перед действием повторно проверяются доступность блока, состояние цели, друзья, инвентарь и отмена события. Слот восстанавливается в finally.

Сборка Gradle офлайн и проверка JAR пройдены: 235 зарегистрированных классов модулей присутствуют. Повторный локальный Fabric Client GameTest в одноразовом мире завершён успешно: MaceAura, SpearAura (включая респавн и два sync в одном тике), AutoCrystal (защита друзей и взрыв), AutoCrystalBase (неверный урон другу, устаревшие планы, отмена, отключение, выход), очистка истории отрисовки. Тест не проверял работающий 6b6t или совместимость со всеми серверными конфигурациями.

Повторить целевой тест локально: `REVIVE_COMBAT_ONLY=1 REVIVE_OFFLINE=1 tools/visual-test/run`.

## 1.7.0-beta.44 — четыре встроенных модуля

ElytraFly, NoSlow, MultiTask и NoFall работают без установленного Meteor Client. Настройки доступны в ClickGUI ThunderHack. Переключатель подключения Meteor из beta.43 удалён.

- Elytra+ → FlightMode — Vanilla, Packet, Pitch40 и Bounce. При смене режима сбрасывается автоматическое управление.
- NoSlow → Mode → Meteor выбирает встроенную реализацию.
- MultiTask позволяет отдельно настроить добычу и атаку при использовании предмета.
- NoFall → Packet работает без ведра и паутины.

В одиночном мире без Meteor проверены настройки ClickGUI, движение и добыча со щитом, падение и полёт. При контрольном падении осталось 11,5 HP, с NoFall Packet — 20 HP. Отдельно проверен запуск с Meteor. На 6b6t поведение не проверялось.

Адаптировано из [Meteor Client 26.2-35](https://github.com/MeteorDevelopment/meteor-client/tree/2385f7b4bb9de1a698b4503254bd32f30fd7a87d). Copyright (c) Meteor Development, GPL-3.0.

## 1.7.0-beta.43 — интеграция с Meteor Client

При установленном Meteor Client в Elytra+, NoSlow, MultiTask и NoFall доступна настройка `Meteor`. Она подключает модуль из уже запущенного Meteor и приостанавливает встроенную реализацию. Для Elytra+ используется ElytraFly. Режимы и параметры меняются в меню Meteor. Его JAR в сборку Revive не входит.

- Если модуль уже был включён в Meteor, Revive оставляет его включённым при отключении связи. В остальных случаях выключение модуля Revive выключает связанный модуль.
- Для NoFall без предметов выберите Packet в Meteor. На время автоматического захода MaceAura или SpearAura Revive приостанавливает запущенный им NoFall. Strafe уступает управление полёту ElytraFly.
- Без Meteor доступны обычные режимы Revive. Проверки проводятся с Meteor 26.2-35 на встроенном сервере Fabric. Работа Packet на 6b6t не подтверждена и зависит от серверной обработки падений.

## 1.7.0-beta.42 — NoFall и совместимость полёта

- Для игры на 6b6t в NoFall выберите `Mode = Items`, `FallDistance = Calc`, `WaterBucket` и `Retrieve`. Включите `Inventory`, если ведро лежит вне хотбара. При необходимости отключите `EnderPearl`, чтобы сохранить жемчуг для боя.
- При падении модуль ищет доступную верхнюю грань по траектории игрока. Он учитывает последний отрезок падения и безопасную высоту персонажа. Предмет применяется после отправки текущей позиции.
- Вода используется только там, где она не испаряется. После приземления модуль проверяет источник и пустое ведро в исходном слоте. Если вода недоступна, он пробует разрешённые запасные предметы, начиная с паутины.
- MaceAura и SpearAura могут взлетать с включённым NoFall в режиме Items. Во время управляемого захода NoFall не ставит воду под атакующего. Strafe уступает управление полёту этих модулей и ElytraTarget.

Проверено на встроенном сервере Fabric 26.2 в выживании. Игрок получил урон при контрольном падении без предметов. С водой он приземлился без урона с высоты 13 и 25 блоков, с заполненным хотбаром и тотемом во второй руке с 17 блоков, с ведром во второй руке с 14 блоков. Ведро вернулось на место. Паутина сработала с 8 блоков. Обычный прыжок не расходовал воду.

На самом 6b6t проверка не проводилась. Режиму Items нужны подходящий предмет и доступная грань до удара о землю. При большой скорости, запрете установки блоков или пропущенном ударе во время автоматического пикирования защита не гарантируется.

## 1.7.0-beta.41 — AutoCrystal для 6b6t

- В AutoCrystal на вкладке Main появился режим `6b6tHvH`. По умолчанию Auto включает профиль на 6b6t.org и его поддоменах. On и Off позволяют включить или отключить профиль вручную.
- Автоматическое упреждение учитывает пинг и движение цели. `MaxLeadTicks` ограничивает автоматическую добавку тремя тиками по умолчанию. Если вручную задано большее значение Extrapolation, используется оно.
- При смещении цели или игрока на 0,4 блока модуль пересчитывает позицию на следующем тике. Перед повторной установкой на том же основании ждёт подтверждения от сервера до 100–750 мс в зависимости от пинга.
- Проверка подходящих оснований создаёт меньше временных объектов. Защита друзей и ограничения собственного урона сохраняются.

Игровые проверки проводились на встроенном сервере Fabric 26.2. На самом 6b6t профиль не проверялся.

## 1.7.0-beta.40 — Aura

- Aura переключается на доступную цель, когда предыдущая выходит из зоны удара. Исправлен расчёт угла обзора на границе ±180°.
- Поиск ограничен ближайшими сущностями. Проверка видимости использует до девяти лучей за один поиск точки на хитбоксе.
- AutoWeapon выбирает топор, если нет меча. Перед ударом Aura даёт серверу время применить характеристики оружия. В режиме Silent возвращается исходный слот.

В одиночной игре на Fabric 26.2 проверены стена при ThroughWallsRange = 0, урон топором, возврат слота и смена цели. На публичных серверах не проверялось.

## 1.7.0-beta.39 — MaceAura, SpearAura, AutoCrystal и ElytraTarget

- В MaceAura и SpearAura настройка `Priority` выбирает ближайшую цель (`Distance`), цель с наименьшим запасом здоровья (`Health`) или ближайшую к прицелу (`Crosshair`). Доступная цель с `LockTarget` сохраняет приоритет. Если один модуль начал полёт, второй ждёт посадки.
- В SpearAura при `Mode = Normal` можно включить `GroundStab` для ударов с земли. По умолчанию он выключен. `StabDelay` задаёт минимальный интервал в тиках. Удар отменяется, если копьё может задеть друга за целью.
- В ElytraTarget при выключенном `Look` камера возвращается после расчёта движения и ускорения ракеты. `AutoDistance` уводит игрока по касательной при сближении и экономит ракеты. `Safe` проверяет препятствия на ближайшем участке полёта. Для взлёта с земли используйте режим `Elytra` в MaceAura или SpearAura.
- В AutoCrystal проверка позиции начинается с основания и свободного места над ним. `ProtectFriends` действует и при разрешённом расходе собственного тотема. После неудачной попытки позиция снова становится доступна по таймеру даже без движения игрока. Модуль приостанавливается на время автоматического захода с булавой или копьём.

## 1.7.0-beta.38 — Meteor Client

ExtraTab меняет аргумент Stream.limit вместо константы 80, которую меняет Meteor Client.

## 1.7.0-beta.37 — SpearAura

В Combat добавлена `SpearAura` — вариант `MaceAura` для копий. Она наследует фиксацию цели, фильтры игроков/мобов, авто-переключение слотов, элитра-заход и восстановление экипировки, но атакует копьём из тега `#minecraft:spears`:
- удар идёт через piercing-механику копья (`STAB` и `PiercingWeapon`); обычный attack-пакет для копья сервер не обрабатывает как урон;
- дальность по умолчанию — 4.5 блока (максимум копья), минимум копья — 2 блока; сближение ближе двух блоков не считается попаданием;
- в режиме `Normal` после доворота выдерживается один дополнительный тик: серверный луч копья строится по `yHeadRot`, который обновляется после отправленного поворота;
- в режиме `Elytra` взгляд удерживается на цели стелс-полётом, поэтому после снятия крыльев удар наносится без лишней задержки; дистанция сброса крыльев увеличена с учётом минимальной дальности копья;
- `MaceAura` и `SpearAura` используют общие проверки приоритета, поэтому Aura/TriggerBot/AimBot/ElytraTarget/Strafe/Speed/AutoArmor/ElytraSwap/ElytraReplace/AntiAim не мешают заходу.

Игровой аудит beta.37 зарегистрировал 235 модулей и 2654 настройки. Проверены удар по дальней зафиксированной цели (ближняя цель не перехватывает лок), реальный урон копьём, возврат слота и полный элитра-цикл: взлёт, пикирование, снятие крыльев, попадание, расход ракеты и восстановление брони/слота. На публичных серверах `SpearAura` не проверялась.

## 1.7.0-beta.36 — MaceAura: лок цели и элитра-заход

`MaceAura` получила режим `Elytra` (теперь режим по умолчанию) и блокировку цели:
- `LockTarget` и `LockTimeout` удерживают одну выбранную цель; она не меняется на более близкую, пока цель валидна, находится в пределах радиуса и не истёк таймаут. В полёте выбор цели зафиксирован с момента запуска, после удара лок сохраняется;
- автоматический запуск с земли: проверяются булава, обычные ракеты без звёзд, элитра, здоровье, свободное пространство и отсутствие конфликтующих модулей; затем игрок взлетает на ракете, набирает высоту, разворачивается к цели, пикирует, в последний момент снимает элитру и бьёт булавой;
- экипировка элитры и возврат прежней брони/слота выполняются через инвентарь, поддерживаются надетые элитры и элитра в инвентаре; приседание/экран/использование предмета/помеха отменяют заход;
- `MaceAura` имеет приоритет над Aura/TriggerBot/AimBot/ElytraTarget/Strafe/Speed/AutoArmor/ElytraSwap/ElytraReplace/AntiAim во время полёта.

Игровой аудит beta.36 проверяет обычный удар, запуск с элитрой, пикирование, снятие элитры, серверно подтверждённый smash, расход ракет и восстановление экипировки.

## 1.7.0-beta.35 — MaceAura и классический ClickGUI

В Combat появился MaceAura. При падении более чем на 1,5 блока модуль выбирает ближайшую доступную цель и наносит один удар булавой. По умолчанию он атакует игроков, пропускает друзей, союзников и невидимые цели. Включите Mobs для враждебных мобов. AutoSwitch выбирает булаву из хотбара, SwitchBack возвращает прежний слот. При выключенном Rotate нужно навестись самостоятельно.

ClickGUI снова использует оформление beta.33. Редизайн beta.34 удалён. Сохранены прозрачность иконок, открытие MapArt, настройки визуальных модулей и отдельный ThunderGUI.

В игровом тесте Fabric 26.2 зарегистрированы 234 модуля и 2623 настройки. Встроенный сервер подтвердил один усиленный удар по кадавру. Проверены возврат слота, фильтр друзей на локальном игроке, раскрытие и прокрутка настроек, закрытие через Esc и P, а также MapArt. На публичных серверах MaceAura не проверялась.

## История переноса

### Перенос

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

## 1.7.0-beta.3 visual review

- ClickGUI fits the category panels into the current window width. The keyboard bind now also closes it and leaves active fields and bind editors in control of their input. The help fits on one line.
- ThunderGui scales to the available viewport. The HUD editor and ThunderGui use no background blur. The credits screen shows the project attribution without a remote contributor list.
- NameTags suppresses the vanilla label when its own player label is shown. JumpCircle and TargetHud read external images only in Custom mode. The packaged PNGs decode successfully.
- FakePlayer assigns a local entity ID before adding the preview player to the world. WorldTweaks now applies its fog settings in the atmospheric render state.
- XRay and BlockESP commands no longer reset the entire world renderer. BlockESP uses the shared Minecraft worker pool and ignores results from an old world or a previous activation. XRay's unused WallHack toggle was removed.

The visual checks cover default settings, selected scene fixtures and GUI interactions. They do not measure FPS or validate every setting, special event or multiplayer renderer. Some legacy settings still lack their original render hooks. For example, NoRender's Bossbar and SignText switches are not connected in this port.

The completed Fabric test used Java 25 with Sodium, Sodium Extra, EntityCulling and Lithium. It enabled and disabled 69 render and HUD modules, opened the title, credits and HUD editor, and opened ThunderGui through its module. ClickGUI rendered expanded settings and closed through Escape and its keyboard bind. All six panels fit at 854 × 480. The custom player label, atmospheric fog and TargetESP particles were checked in an isolated single-player scene. The process exited cleanly.

## 1.7.0-beta.4 visual fixes

- BlockESP caches matches per loaded chunk section, skips sections whose palettes contain no matches and limits scanning to 48 palette checks and two full sections per tick. Block updates refresh the affected cache entries. Rendering visits sections with matches.
- StorageEsp shares one container snapshot across frames and refreshes it every five game ticks. Container searches use the player's actual chunk at negative coordinates.
- NoRender applies Bossbar, SignText and NoWeather to the 26.2 renderer. NoWeather hides rain and snow visuals.
- Tooltips opens a read-only shulker preview with a middle click in a container screen. Escape closes the preview and leaves the inventory open.
- Shaders offers independently configurable outlines and solid or pulsing fill on players and end crystals through the 26.2 entity renderer. Default, Smoke, Gradient, Snow and Fade use a 26.2 fullscreen pipeline with independent hand and entity settings. The hand mask uses the first-person depth buffer. The effect uses bounded edge sampling with a maximum line width of 16 pixels.

The isolated 26.2 client with Sodium, Sodium Extra, EntityCulling and Lithium ran all five modes on a crystal and first-person hand. The test checked cache updates after removing and placing blocks, weather suppression and restoration, shulker slot positions and Escape handling. Screenshots cover the sign, boss bar, effects and inventory. No multiplayer or frame-rate benchmark was performed.


## 1.7.0-beta.9 — продолжение переноса

Подключены настройки Media Skin Protect и Nick Protect, в том числе подмена имён в системных сообщениях. Вернуты CustomBob, IgnoreBots в LogoutSpots, уменьшение лодок HideBoat и фильтры NoSlow для песка душ, мёда, ягодного куста и блока слизи. Маскировка системного сообщения преобразует его в обычный текст, поэтому исходное форматирование такого сообщения теряется.

На Java 25 тестовый клиент с Sodium, Sodium Extra, Lithium и EntityCulling открыл временный мир и завершил существующий сценарий без ошибки. Этот сценарий не проверяет все перечисленные переключатели и не проверяет сетевое поведение. Режимы моделей PopChams и LogoutSpots и остальные отсутствующие функции 1.21 ещё требуют переноса.


## 1.7.0-beta.10 — модели PopChams и LogoutSpots

В PopChams добавлены модели игроков, режимы Simple и Textured, прозрачность, движение, вращение и внешний слой. LogoutSpots поддерживает Chams, TexturedChams и Box. Игровая сцена с подставным игроком подтвердила появление окрашенной модели PopChams и завершилась без вылета. Эффект использует стандартное смешивание 26.2, поэтому его внешний вид может отличаться от оригинального эффекта. LogoutSpots при выходе игрока с настоящего сервера и все варианты настроек не проверены.


## 1.7.0-beta.11 — NoSlow

Подключено управление скольжением на льду и слизи для локального игрока. Поведение не проверено в многопользовательской игре. Остальные неперенесённые функции 1.21 сохраняются как незавершённые.


## 1.7.0-beta.12 — BoatFly и ElytraRecast

Возвращены настройки SpoofPackets и Jitter в BoatFly и настройки Exploit и AllowBroken в ElytraRecast. Режимы ElytraRecast включены и переключены в тестовом одиночном мире без вылета. Полёт, работа повреждённых элитр и поведение пакетов лодки на сервере не проверены. Перенос всех возможностей оригинала не завершён.


## 1.7.0-beta.13 — размытие ClickGUI

В ClickGUI возвращён переключатель Blur. Размытие использует встроенный параметр Minecraft «Menu Background Blurriness» и не запускается во время загрузочного оверлея. При значении 0 в настройках игры эффект отключён. Проверен отдельный клиент с Sodium, Lithium и EntityCulling на Intel HD 4600, включая открытие ClickGUI, закрытие через Escape и несколько повторных закрытий через P. Снимок экрана подтверждает размытие. Измерение FPS не проводилось. Полный перенос остальных функций оригинала не завершён.


## 1.7.0-beta.14 — XRay WallHack

В beta.14 WallHack работал только с Sodium 0.9.4, выбранная руда в темноте была плохо видна, жидкости и рендерер без Sodium не поддерживались. Эти ограничения устранены в beta.17 для Sodium 0.9.4 и Fabric/Indigo; проверены яркость руды, вода, лава и восстановление после выключения. Другие версии Sodium и альтернативные рендереры отдельно не проверялись.


## 1.7.0-beta.15 — Chams

Возвращены HandItems, HandItemsColor и AlternativeBlending. Для рук и предметов используется цветовой проход по маске глубины, полученной во время отрисовки от первого лица. Для игроков и кристаллов альтернативное смешивание использует стандартный энергетический слой 26.2, поэтому результат может отличаться от оригинала 1.21. В тестовом мире с Sodium проверены окрашивание предмета, оба режима смешивания кристалла, совместное включение Shaders и возврат исходной картинки после выключения. Другие предметы, игроки и многопользовательская игра отдельно не проверялись. Полный перенос остальных функций оригинала не завершён.


## 1.7.0-beta.16 — HitBoxes

Подключено увеличение хитбоксов других сущностей на стороне клиента с учётом XZExpand, YExpand и AffectToAura. Как в оригинале, изменение затрагивает обращения к хитбоксу клиента, включая расчёты столкновений. Собственный игрок и локальный сервер не изменяются. В тестовом мире проверены размеры подставного игрока, исключение собственного игрока и восстановление размеров после выключения. Поведение на удалённых серверах не проверялось.

## 1.7.0-beta.17 — XRay, резолверы Aura и OptiFine Cape

WallHack теперь показывает выбранные блоки с полной яркостью и скрывает остальные блочные модели в Sodium 0.9.4 и стандартном Fabric/Indigo рендерере. Добавлен отдельный фильтр воды и лавы. Изолированные игровые сцены проверили алмазную руду, воду и лаву за камнем, их выбор по отдельности и восстановление после выключения. Другие версии Sodium и альтернативные рендереры отдельно не проверялись.

Вернуты режимы Aura Resolver Predictive, Advantage и BackTrack через историю интерполяции игроков 26.2. Тест проверил вычисленные позиции и восстановление координат после каждого режима. Поведение атаки и компенсация задержки на удалённом сервере не проверялись.

OptiFine Capes получает текстуры через HTTPS в ограниченном фоновом пуле и применяет их к накидке и элитрам. Проверены подставная текстура и загрузка публичной накидки. При недоступности OptiFine используется исходный скин. Список пользователей обновляется по имени из профиля.

Исправлена обработка кликов в раскрытом модуле ClickGUI: настройка за видимой границей прокручиваемой категории больше не получает клик. Это устраняет ложное ощущение, что нижние параметры исчезли или пропали при открытии конфигурации. Полный интерактивный GUI сценарий со всеми модулями ещё не проверен.


## 1.7.0-beta.18 — AntiAim и AutoCrystal

В AntiAim исправлен `AllowInteract`: он теперь приостанавливает изменение углов при удержании атаки или использования. Раньше проверка атаки была продублирована, поэтому использование предмета не учитывалось.

В AutoCrystal флаг завершённого поворота теперь учитывает pitch вместе с yaw. До установки выполняется проверка луча на целевой блок; это предотвращает попытку установки до доведения углов и при несовпадении прицела с блоком. Идентификатор последней сущности сделан `volatile`, так как обновляется обработчиком сетевых пакетов и читается игровым потоком при IDPredict. Multiplayer сценарий установки/атаки и серверные варианты ротации после изменения не проверялись. Ручная настройка Extrapolation сохранена; автоматический Smart прогноз отсутствует, как и в исходнике 1.21.

На текущий момент в ModuleManager зарегистрирован 221 модуль из 230 в исходнике 1.21. Не перенесены девять модулей: `BowPop`, `ChorusExploit`, `EbatteSratte`, `NoCommentExploit`, `PacketFly`, `Regen`, `Spammer`, `UnHook`, `Velocity`. Чистая сборка beta.18 успешна, проверка JAR подтвердила 221 зарегистрированный модуль. Игровой сценарий с Sodium завершился успешно, включая существующие проверки ClickGUI и визуальных модулей; он не проверяет сетевое поведение AutoCrystal и физическое нажатие кнопки Use в AntiAim.


## Addon API and beta.18 template

Сохранена схема оригинала: сторонний Fabric-мод объявляет entrypoint `thunderhack` с реализацией `IAddon`; менеджер загружает его при старте игры и регистрирует модули, команды и HUD-элементы. Добавлен отдельный `addon-template` для Minecraft 26.2 / Fabric с примером модуля ClickGUI, команды `.exampleaddon` и README по сборке. Шаблон использует JAR beta.18 только на этапе компиляции и не встраивает его в addon JAR.

Шаблон успешно собран. Тестовый клиент загрузил его вместе с beta.18, выполнил entrypoint, зарегистрировал пример модуля и команду; число модулей выросло с 221 до 222. Существующий визуальный игровой сценарий завершился успешно. Горячая загрузка аддонов во время игры не поддерживается.


## 1.7.0-beta.19 — ThunderGui в стиле TF2 Internal

Альтернативный экран ThunderGui подогнан под сетку и композицию меню TF2 Internal: крупная стеклянная рамка, отдельная боковая панель, сгруппированные категории с пиктограммами, заголовок с анимированной волной, круговые кнопки и широкие капсульные вкладки. Название и разделы оставлены ThunderHack Revive. Для списка модулей и настроек сохранены отдельные панели; выбор категории, поиск, переключение модулей, редактирование настроек, Configs и Friends используют прежние действия.

Размер окна и отступы настроены под 1280×720; для меньшего экрана меню масштабируется и остаётся внутри окна. Для `ModuleButton` стеклянный стиль включается только внутри ThunderGui, обычный ClickGUI сохраняет свой стиль. Сборка `./gradlew jar` подтверждает компиляцию. В игровом клиенте этот вариант ThunderGui и его клики после изменения не проверялись.


## 1.7.0-beta.20 — NoSlow, NoFall и MultiTask

В NoSlow обработка замедления теперь определяется по анимации предмета: отдельно учитываются еда и напитки, луки/арбалеты/трезубцы/копья, щиты и утилиты (подзорная труба, рог, кисть, bundle). Добавлены опции для паутины и рыхлого снега. Matrix3 использует исходные значения ввода при расчёте коэффициента, а режим MusteryGrief после краткого нажатия возвращает прежние состояния Shift и спринта.

В NoFall добавлены режимы `SpoofGround` и `MLGAssist`. `Rubberband` и `MLGAssist` отправляют не более одного ground-пакета за падение; режим `SpoofGround` помечает один следующий пакет перемещения. Флаг подмены земли сбрасывается после приземления и при выходе из падения, чтобы он не влиял на последующие обычные перемещения. Режим Items теперь восстанавливает слот и угол камеры, проверяет наличие ведра при сборе воды и не повторяет успешное спасательное действие каждый тик.

В MultiTask добавлены независимые переключатели атаки и добычи. При использовании предмета модуль начинает добычу один раз, затем продолжает прогресс, прекращая её при отпускании атаки, смене цели или отключении модуля.

JAR собран на Fabric 26.2. Поведение новых режимов NoFall и NoSlow на play.6b6t и сетевое поведение MultiTask в игре после этих изменений отдельно не подтверждались.


## 1.7.0-beta.21 — Animations: смена предметов

Исправлено зависание отображаемого предмета при включённых `DisableSwapMain` и `DisableSwapOff`. В 26.2 `ItemInHandRenderer` рисует кешированные стеки `mainHandItem`/`offHandItem` и обновляет их только после опускания руки ниже 0.1; принудительное удержание высоты на единице больше не мешает обновлению, потому что обработчик `tick` теперь сам берёт текущие предметы из рук игрока.

В визуальный автотест добавлена проверка переключения хотбара при включённом Animations. Сценарий прошёл в одиночном мире Fabric 26.2. Помимо смены основного предмета из задачи, проверялось, что кешированный предмет действительно меняется на выбранный слот. На play.6b6t и с дополнительными настройками рук изменение не проверялось.


## 1.7.0-beta.22 — возвращённые модули из 1.21

В порт возвращены восемь из девяти ранее исключённых модулей: `BowPop`, `ChorusExploit`, `EbatteSratte`, `NoCommentExploit`, `PacketFly`, `Spammer`, `UnHook` и `Velocity`. `Regen` по-прежнему не включён. В ModuleManager теперь зарегистрировано 229 модулей из 230 в исходнике 1.21.

`BowPop` использует пакеты движения 26.2 и прежние режимы Strong, Fast, Strict, Phobos и WB. `ChorusExploit` удерживает входящий `ClientboundPlayerPositionPacket` до подтверждения и применяет его через `handleMovePlayer`. `EbatteSratte` и `Spammer` читают свои файлы из `ThunderHackRecode/misc/`; отправка чата переведена на актуальные методы клиента. `NoCommentExploit` и восстановленный `GuiScanner` используют экранный API 26.2, а проверка чанка теперь требует совпадения и X, и Z. `PacketFly` и `Velocity` переведены на `ServerboundMovePlayerPacket`, `ClientboundSetEntityMotionPacket` с `Vec3` и `Optional<Vec3>` в `ClientboundExplodePacket`; для изменения неизменяемых записей добавлены аксессоры. `UnHook` отключает остальные модули, очищает чат и лог, скрывает меню клиента и восстанавливает состояние по коду из чата или при выключении. Вызов `EventAttack` с целью атаки восстановлен в `Player.attack`, поэтому модули, зависящие от цели, получают её снова.

Чистая сборка beta.22 прошла, проверка JAR подтвердила наличие 229 классов модулей. Игровой сценарий проверил регистрацию всех восьми модулей и изменение пакетов `ClientboundSetEntityMotionPacket`, `ClientboundPlayerPositionPacket` и `ClientboundExplodePacket` через новые аксессоры; существующие проверки анимаций, ClickGUI, карты и Chams также завершились успешно. Игровое поведение `PacketFly`, `Velocity`, `ChorusExploit`, `NoCommentExploit`, `Spammer`, `EbatteSratte` и `UnHook` на play.6b6t и на живом сервере не проверялось. В `UnHook` очистка `latest.log` и переименование папки конфига сохранены из оригинала и требуют отдельной проверки на копии профиля.


## 1.7.0-beta.23 — исправления по аудиту

Исправлена часть дефектов, найденных при статическом аудите. В бою `AutoCrystal` и `AutoCrystalBase` больше не отправляют пакеты и не меняют состояние игры из `Managers.ASYNC`; `LegitHelper` и `ElytraSwap` переведены на выполнение игровых действий в главном потоке, а `AutoAnchor` и `AutoBed` троттлят тяжёлый расчёт. `AutoTotem` сканирует якоря вокруг игрока, `PistonAura` использует разрешённую позицию поршня, `TriggerBot` клампит диапазон задержки, `Step` снова поддерживает высоту 2.5, `HotbarReplenish` больше не путает режимы QUICK_MOVE/SWAP. `SpeedMine`, `ElytraPlus`, `AutoFish`, `MiddleClick` и `AutoEat` также переведены на безопасные главнопоточные действия и синхронизацию слота.

В клиенте исправлены разбор `RPC.txt`, остановка потока RPC, однорежимные вейпоинты, аварийный путь `ChatTranslator` и гонка `UnHook` при быстром выключении. В утилитах исправлены мутация `AABB` в Fade-рендере, неверный слот `findBed`, чтение слотов за границей инвентаря, `bestDistance` в `LegitHelper`-расчёте, `raycastGhost`, гонка списка модулей в `AsyncManager`, повторная рассылка `EventDeath`, таймаут проверки прокси. В миксинах добавлены недостающие null-проверки, синхронизирован резолвер Aura. В misc исправлены спираль и проверка чанков `NoCommentExploit`, null-состояния `ServerHelper`/`ChestStealer`/`ChorusExploit`, очистка `VisualRange`, потоки `AutoFish`/`MiddleClick`, троттлинг `StashLogger` и видимость списков `Spammer`/`AutoEZ`. В рендере исправлены null в `LogoutSpots`, деление на ноль в `XRay`, `OnlySelf` в `Trails`, утечка `HitParticles`, null-проверка `BreakHighLight`, троттлинг `StorageEsp`, а `HoleESP`/`VoidESP` выполняют чтение мира в главном потоке.

Чистая сборка beta.23 и проверка JAR прошли; игровой автотест (`REVIVE_VISUAL_TEST PASSED`) продолжает проходить. Часть найденных medium-замечаний (тяжёлые per-tick/per-frame сканы `HoleFill`, `Breaker`, `Speed`, `HoleSnap`, `Trails`/`Trajectories`, аллокации `AutoCrystal`/`Aura` и др.) в эту бету не включалась и оставлена для отдельной оптимизации. Аудит не покрывал `hud`, `gui` и `commands` — их сабагенты не завершились из-за лимита.


## 1.7.0-beta.24 — автообновление и обновлённые обходы

Система онлайна и телеметрии удалена: `TelemetryManager`, настройка `Telemetry`, вызовы из `AsyncManager`/`Managers`, счётчик в главном меню и зависевшие от него значки в `NameTags`/Friends убраны.

Добавлен `UpdateManager`: при запуске клиент читает список GitHub-релизов `squishycatt/thunderhack-revive`, выбирает более новую версию с SHA-256, скачивает JAR и `SHA256SUMS`, сверяет контрольную сумму, сохраняет бэкап старого JAR в `ThunderHackRecode/updates/` и подменяет файл мода. После установки в главном меню появляется строка об обновлении и необходимости перезапуска. В dev-окружении и при недоступности GitHub обновление не применяется.

Добавлены новые режимы обходов по мотивам LiquidBounce: `NoFall` — `Vulcan` и `Verus`; `NoSlow` — `Intave` (release-use-item); `Velocity` — `Reversal` и `Grim2344`. Поведение этих режимов на живых серверах и актуальных античитах не проверялось.

Сборка и JAR-проверка beta.24 прошли; игровой автотест прошёл. Автообновление в реальном запуске (с заменой JAR) и новые обходы на play.6b6t требуют отдельной проверки.


## 1.7.0-beta.25 — Polar-обходы

Добавлены режимы под античит Polar по мотивам открытых реализаций FDPClient/LiquidBounce: `NoFall` — `Polar` (сброс падения и spoof onGround на один пакет), `Speed` — `Polar` (прыжок + strafe 0.33, timer 1.05 на земле), `AntiWeb` — `Polar` (микропрыжок и ускорение в паутине), `Flight` — `Polar` (плавный вертикальный полёт с горизонтальным strafe), `Velocity` — `PolarBlock` (сброс горизонтального knockback при блоке над головой на земле), `Scaffold` — `Polar` (рандомизация шага safewalk от 0.03 до 0.07). Остальные режимы сохранены.

Сборка и JAR-проверка beta.25 прошли, игровой автотест прошёл. Работоспособность Polar-режимов на реальном сервере с Polar не проверялась.


## 1.7.0-beta.26 — FunTime-профиль по публичному конфигу LiquidBounce

Режимы `FunTime` приведены ближе к публичному конфигу LiquidBounce `funtime.json` (LiquidCloud): `NoFall` — `SpoofGround` со Smart-дистанцией и сбросом fallDistance; `NoSlow` — поведение `Grim2360` (offhand use-item / смена слота); `AntiWeb` — jump+strafe в паутине как у `Grim2365`/`NewGrim`; `Speed` — BlocksMC-подобный разгон с timer 1.05/0.98 и 1.2 на земле; `Velocity` — `ExemptGrim117` с отменой knockback и отправкой 4×PosRot + STOP_DESTROY_BLOCK через случайные 36–40 тиков. `Scaffold` FunTime остаётся приближением через рандомизацию safewalk; полноценный `GodBridge` из конфига не портирован. `Flight` FunTime оставлен экспериментальным и конфигом не подтверждён.

Сборка и JAR-проверка beta.26 прошли, игровой автотест прошёл. На play.funtime.su поведение не проверялось.


## 1.7.0-beta.27 — TargetStrafe под FunTime

В `TargetStrafe` добавлен режим `Mode = FunTime` (по умолчанию) по образцу `Motion` из конфига FunTime: движение вокруг цели использует текущую горизонтальную скорость игрока вместо собственной формулы разгона, требует ввода движения и не блокируется при включённом Speed. Автопрыжок в этом режиме не дублируется, если Speed уже включён. Старый режим сохранён как `Legacy`.

Сборка, JAR-проверка и игровой автотест beta.27 прошли. На play.funtime.su не проверялось.


## 1.7.0-beta.28 — LiquidAura и LiquidTargetStrafe

Добавлены отдельные модули `LiquidAura` (COMBAT) и `LiquidTargetStrafe` (MOVEMENT) по мотивам LiquidBounce. `LiquidAura`: выбор цели по дистанции/FOV/здоровью, обычный и сквозь стены радиус, FOV-фильтр, плавные ротации, CPS-диапазон, опциональные криты и сохранение спринта. `LiquidTargetStrafe`: режимы Motion (текущая горизонтальная скорость) и Input (подмена вектора ввода), радиус орбиты, target fallback на LiquidAura/Aura/ближайшего игрока.

Сборка и игровой автотест beta.28 прошли. На реальном сервере модули не проверялись; это упрощённый порт, а не полный набор всех подмодулей LiquidBounce (AutoBlock, FightBot, MoveCorrect и т.д.).


## 1.7.0-beta.29 — снижение потребления памяти

Убраны лишние аллокации в горячих местах: `Core` чистит `InteractionUtility.awaiting` через итератор без копии `HashMap` каждый тик, `AsyncManager` больше не копирует список всех модулей каждые 100 мс, `NotificationManager` не копирует список уведомлений каждый кадр. `Core.deadPlayers` очищается при входе в мир.

Ограничены разрастающиеся кэши: `NoCommentExploit` больше не хранит всю спираль координат (генерирует последовательно) и ограничивает `dots`/`consoleout`; `BreadCrumbs` по умолчанию хранит 300 точек (максимум 2000 вместо 99999); `LogoutSpots` ограничивает число запомненных вышедших игроков; `Trails` и `HitParticles` ограничивают число частиц и очищают данные при выключении/выходе; `KillEffect` очищает карты сущностей при выключении/выходе.

Сборка, JAR-проверка и игровой автотест beta.29 прошли.


## 1.7.0-beta.30 — дописаны LiquidAura и LiquidTargetStrafe

`LiquidAura`: фильтр `HurtTime`, `IgnoreShield`, `AttackCooldown`, `AutoJump`, режимы ротаций `Smooth/Snap`, базовый `AutoBlock` щитом и `UnpressShield` (снятие блока перед ударом и возврат после). `LiquidTargetStrafe`: `ControlDirection` (стрейф по A/D), `EdgeCheck` с `MaxFallHeight`, `VoidCheck`, `AdaptiveRange` (уменьшение радиуса при опасной точке) и fallback цели по дистанции.

Сборка, JAR-проверка и игровой автотест beta.30 прошли. Поведение на сервере не проверялось.


## 1.7.0-beta.31 — LiquidAura/TargetStrafe, Scaffold, память и автотест

`LiquidAura`: добавлены `AutoWeapon` (Smart/Sword/Axe), `FailSwing` с отдельным радиусом, режимы `AutoBlock` (`Basic/Interact/Fake/Blink`, `Blink` пока использует пакетный путь `Basic`), `PauseOnUnblock`, режимы ротаций `Smooth/Snap/Linear/Acceleration/Sigmoid`, вторичная сортировка цели (`TargetSort2`), `SimulateInventoryClosing`, а также требования `RequireSpace/RequireSpeed/RequireGround`. `LiquidTargetStrafe`: требования `RequireSpace/RequireSpeed/RequireKillAura/RequireGround`.

`Scaffold`: добавлен режим `GodBridge` — отключает safewalk и использует более осторожный offset; это упрощённая реализация, без полного порта LB-ротаций/ledge-логики.

Производительность: `Aura` и `AimBot` больше не создают `CopyOnWriteArrayList` для промежуточного списка целей, `AutoCrystal` не копирует карту renderPositions каждый кадр, `HoleFill` переиспользует список дыр.

Тесты/UX: добавлены недостающие описания для 45 модулей (включая все HUD-элементы). `tools/visual-test/FeatureAudit.java` теперь проверяет регистрацию `LiquidAura`/`LiquidTargetStrafe`, наличие описания у каждого модуля и читаемость всех настроек. На beta.31 аудит прошёл: 231 модуль, 2519 настроек.

Сборка, JAR-проверка и игровой автотест beta.31 прошли. На сервере не проверялось.


## 1.7.0-beta.32 — вотермарка ThunderHack Revive

В `WaterMark` заменено отображение `recode`/`Recode` на `revive`/`Revive`: большой режим теперь показывает `THUNDERHACK revive`, малый Blurry-режим — `Revive`.

Сборка, JAR-проверка и игровой автотест beta.32 прошли.


## 1.7.0-beta.33 — качественный ElytraTarget

Добавлен отдельный модуль `ElytraTarget` (COMBAT) по мотивам LiquidBounce:
- выбор цели: `Range`, `FOV`, `Players`, `Mobs`, `IgnoreInvisible`, `HurtTime`, `OnlyVisible`, `LockTarget`; приоритет берётся из Aura/LiquidAura, иначе ищется ближайшая подходящая цель;
- ротации: `Rotate`, `Sharp`, `YawSpeed`, `PitchSpeed`, `MicroAdjust`, `Look`, `IgnoreKillAuraRotation`, `AutoDistance` + `IdealDistance`, `Prediction` (`Simple/WithGravity`), `PredictionMultiplier`, `GlidingOnly`, `RotateAt` (`Eyes/Center`);
- безопасность: `Safe` (подъём при предсказанной коллизии) и `AlwaysGlide`;
- авто-фейерверк: `AutoFirework`, `FireworkMode` (`Normal/Packet`), `ExtraDistance`, `CooldownMin/Max`, `SlotResetDelay`;
- `Rotations` больше не применяет ротацию Aura/Focused, пока ElytraTarget ведёт цель и включён `IgnoreKillAuraRotation`.

Сборка, JAR-проверка и игровой автотест beta.33 прошли; аудит: 232 модуля, 2554 настройки.


## 1.7.0-beta.34 — ClickGUI, TargetESP и визуальные модули

**ClickGUI:** обновлены заголовки категорий (одиночная иконка, выравнивание влево, акцент открытой категории, hover), скруглённые панели и строки, отдельные состояния включённого/наведённого/раскрытого модуля, отступы текста, новые переключатели и ползунки, рамки образцов цвета, скруглённые бинд-плашки. Добавлен скроллбар в режиме `ScrollMode=New`; ПКМ раскрывает любой модуль, у которого есть настройки. Декоративная шестерёнка из-под настроек удалена. Фоны иконок категорий (`textures/gui/headers/*.png`) переведены в прозрачные PNG с сохранением формы/цвета иконок. Управление (ЛКМ/ПКМ/СКМ, P, Esc, поиск) и отдельный ThunderGUI сохранены.

**TargetESP (Aura):** добавлены `UseHudColor`, `Color1`, `Color2`, `Opacity`, `Scale`, `Speed`, `Direction` и `Glow`. Настройки показываются только при `Aura.ESP=ThunderHack`; `Color1/Color2` — только при выключенном `UseHudColor`. Те же параметры используются для TargetESP в AutoCrystal и ESP. `Glow > 1` добавляет дополнительную линию, по умолчанию `Glow=1` (без дополнительных проходов).

**Tracers:** `LineWidth`, `Range`, `IgnoreInvisible`, `ThroughWalls`.

**ItemESP:** `Range` теперь фильтрует и 2D-подписи, и 3D-круги; `BoxScale` применяется только в `Mode=Rect`; добавлены `ShowCount`, `ShowDistance`, `ShadowSize`.

**StorageEsp:** `Range` применяется к блокам, ItemFrame и MinecartChest; добавлены `OutlineWidth` и `DistanceFade`.

**Проверки:** `tools/visual-test/FeatureAudit.java` проверяет видимость новых опций, сохранение настройки через save/load модуля, ПКМ-раскрытие, прокрутку до последней настройки, закрытие Esc и биндом, делает скриншоты. Игровой тест beta.34 прошёл; аудит: 232 модуля, 2575 настроек. Отдельный FPS-бенчмарк не снимался; новые дорогие эффекты по умолчанию отключены, шестерёнка и лишние фоновые проходы удалены.

Скриншоты: `dist/screenshots/beta.34/ClickGUI-Aura.png` и `dist/screenshots/beta.34/ClickGUI-ItemESP.png`.

Сборка, JAR-проверка и игровой автотест beta.34 прошли.

### MapArt в beta.34

Положите схему в папку `mapart` игрового экземпляра. Откройте `.mapart` или Player → MapArt, выберите файл, укажите X/Y/Z минимального угла и нажмите Start. По умолчанию игрок стоит на месте. Для движения выберите проход по строкам или столбцам.

Поддерживаются Sponge v2/v3, Litematica, MCEdit и структуры Minecraft. В одиночном выживании проверены ввод координат, ожидание ресурсов, восстановление сохранённой задачи, ремонт, опоры ковров и проход вдоль ряда из 10 блоков. Проверка ряда показала 0 расхождений. Для 65 792 блоков проверены загрузка и ограничение работы за тик. Полная стройка такого размера и сетевые серверы не проверялись.
