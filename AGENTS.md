# Правила разработки плагина MilRPItems (Paper/Purpur 26.4, Java 21+)

## 1. Общие ограничения
- **Никогда не запускай команды компиляции, Maven, Gradle или поиск JDK в терминале.** Сборка проекта происходит исключительно в облаке через GitHub Actions при пуше в ветку `main`.
- Используй только современный Paper API 26.4 и Adventure API (`Component`, `LegacyComponentSerializer`). Запрещены устаревшие методы Spigot (`§`-коды в коде, `ItemMeta#setCustomModelData` вместо `setItemModel`).
- Все сетевые запросы (API, HTTP, БД) должны выполняться строго асинхронно (`runTaskAsynchronously`), а взаимодействие с миром/игроками — только в основном потоке (`runTask`).

## 2. Архитектура и распределение по пакетам

Запрещено писать бизнес-логику и слушатели событий в главном классе `com.milrp.MilRPItems`. Главный класс отвечает только за инициализацию менеджеров, регистрацию слушателей/команд и очистку кэша в `onDisable`.

Весь код строго делится по пакетам:

### `com.milrp.data` — immutable-модели данных (Registry)
- `GunData` — неизменяемая модель данных огнестрельного оружия (ID, урон, магазин, звуки, баллистика).
- `MeleeData` — неизменяемая модель данных холодного оружия (ID, урон, эффекты при ударе, спецспособности).
- `BlockData` — неизменяемая модель данных кастомных блоков (ID, тип действия, меню, ящики, крафты).
- `ItemData` — неизменяемая модель данных предметов (ID, тип, действия по использованию).
- Все данные загружаются в `ConfigManager` при старте (`onEnable`) и перезагрузке (`/milrp reload`), хранятся в `Map<String, ...>` в памяти для мгновенного доступа во время игры.

### `com.milrp.managers.ConfigManager` — реестр и фабрика предметов
- `loadAllConfigs()` — загрузка всех секций из `config.yml` (`items`, `weapons`, `melee`, `blocks`) в кэш при старте.
- `reload()` — перезагрузка конфига и обновление кэша по команде `/milrp reload`.
- `buildItem(id, amount)` — создание `ItemStack` из кэша данных (без повторных обращений к `getConfig()`).
- Публичный API для других плагинов (`getItemId`, `getItemType`, `getGunByStack`, `getMeleeByStack`, `getBlockByStack`).

### `com.milrp.mechanics.ActionExecutor` — универсальный обработчик действий
- Поддерживает строковые действия для `use.actions` у предметов/мечей и `on_hit_actions` у мечей:
  - `[sound] <звук> <громкость> <тон>`
  - `[effect] <эффект>:<секунды>:<уровень>`
  - `[launch] <сила>` — рывок в направлении взгляда
  - `[particle] <частица> <количество>`
  - `[message] <текст>`
  - `[console] <команда с %player%>`
- Сохраняет обратную совместимость со старыми полями (`effects`, `sound`, `particle`, `launch`).
- Выполняет действия в основном потоке через `actionExecutor.executeAction(player, action)`.

### `com.milrp.weapons.GunListener` — логика огнестрельного оружия
- Используется **только для секции `weapons`** (`item_type = WEAPON`).
- Стрельба физическими снарядами `Snowball` (`bullet_speed`, `bullet_gravity`, `bullet_model`) с очередью при зажатии ПКМ (через `DataComponentTypes.CONSUMABLE` или `PlayerInteractEvent`).
- Урон и множитель в голову записываются в PDC снаряда (`bullet_damage`, `bullet_headshot_mult`) и применяются в `ProjectileHitEvent`.
- Перезарядка по клавише `F` (`PlayerSwapHandItemsEvent` с отменой события) с таймером в ActionBar и списанием патронов `ammo_id` из инвентаря.
- Прицеливание на `Shift` (зум через `SLOWNESS` и подмена `setItemModel` на `aim_model`).
- Возврат `true` из `handleShoot()` или `handleActivate()` для подавления обработки в других слушателях.

### `com.milrp.listeners.BlockListener` — кастомные физические блоки
- Любой кастомный блок из секции `blocks` в `config.yml` ставится как реальный твёрдый блок **`Material.NOTE_BLOCK`** (для полноценной коллизии, рамки наведения и возможности ставить блоки друг на друга) + сущность **`ItemDisplay`** в центре блока (`+0.5, +0.5, +0.5`) с масштабом `1.002f` (`Transformation`) и тегом `block_id` в PDC.
- При клике ПКМ (`Action.RIGHT_CLICK_BLOCK`) по `NOTE_BLOCK`, если в его центре есть `ItemDisplay` с `block_id`, событие обязательно отменяется (`e.setCancelled(true)`), чтобы не играла нота, и открывается меню/хранилище блока (`openMenu`).
- При ударе ЛКМ (`Action.LEFT_CLICK_BLOCK`) по такому `NOTE_BLOCK` засчитываются удары (`hits`), а при разрушении вызывается `BlockBreakEvent` (для проверки приватов), убирается `NOTE_BLOCK` (`Material.AIR`), удаляется `ItemDisplay` и выпадает лут + предмет блока.
- Не использует `BARRIER` или `Interaction`.

### `com.milrp.listeners.ItemUseListener` — использование предметов и холодное оружие
- Расходники: активация через `PlayerInteractEvent` с правым кликом, проверка `delay` (задержка) и `cooldown` (перезарядка).
- Холодное оружие (секция `melee` или `type: MELEE`): ближний бой (`EntityDamageByEntityEvent` с кастомным уроном), эффекты при ударе (`on_hit_actions` через `ActionExecutor`) и спецспособности по ПКМ (через стандартный механизм `use` без патронов и снарядов).
- Защита от броска предмета во время перезарядки (`PlayerDropItemEvent`).

### `com.milrp.gui.MenuListener` — GUI и хранилища
- Работа каталога `/milrp menu`, меню крафтов/выдачи блоков.
- Хранилища (`action: STORAGE`) сохраняют содержимое в PDC сущности `ItemDisplay` (`contents`) и блокируют одновременное открытие одним и тем же ящиком двумя игроками для защиты от дюпа.
- Защита от использования кастомных предметов в ванильном верстаке (`PrepareItemCraftEvent`).

### `com.milrp.commands.MilRPCommand` — административные команды
- `/milrp menu` — открытие каталога предметов.
- `/milrp give <id> [amount]` — выдача предмета по ID из кэша.
- `/milrp removeblock` — удаление ближайших кастомных блоков.
- `/milrp reload` — перезагрузка конфига и обновление кэша через `ConfigManager.reload()`.

### `com.milrp.MilRPItems` — главный класс
- Только инициализация: создание `ConfigManager`, `ActionExecutor`, регистратор слушателей и команд.
- Методы `onEnable()` и `onDisable()` — запуск и очистка ресурсов.
- Публичные методы `openCatalog()`, `give()`, `consume()`, `openMenu()`, `openStorage()`, `saveStorage()`, `breakFurniture()` для использования в слушателях.
- **Никакой бизнес-логики, обработки событий или сетевого кода!**

## 3. Стандарты реализации механик

### А. Кастомные физические блоки (мебель, ящики, терминалы)
- **Только `NOTE_BLOCK` + `ItemDisplay`** (масштаб `1.002f`, позиция `+0.5, +0.5, +0.5`).
- ПКМ по блоку: отмена звука ноты (`e.setCancelled(true)`), открытие меню/хранилища.
- ЛКМ по блоку: удары (`hits`), `BlockBreakEvent`, удаление блока (`AIR`), выпадение лута.

### Б. Кастомные меню и хранилища (GUI)
- Все GUI используют собственный `InventoryHolder` (`Menu` или `Storage`).
- Запрещено перетаскивание/взятие кнопок интерфейса (`e.setCancelled(true)`).
- Хранилища (`action: STORAGE`) сохраняют содержимое в PDC (`contents`), защищают от дюпа (только один игрок одновременно).

### В. Огнестрельное оружие (секция `weapons`, `item_type = WEAPON`)
- **Только физические снаряды `Snowball`** (`bullet_speed`, `bullet_gravity`, `bullet_model`).
- Магазин хранится в PDC (`mag_ammo`, `INTEGER`).
- Очередь при зажатии ПКМ (через `CONSUMABLE` или `PlayerInteractEvent`).
- Перезарядка по `F` (`PlayerSwapHandItemsEvent` с отменой), таймер в ActionBar.
- Прицеливание на `Shift` (`SLOWNESS` + `aim_model`).

### Г. Холодное оружие (секция `melee` или `type: MELEE`)
- **Нет снарядов и магазинов!** Урон в ближнем бою (`EntityDamageByEntityEvent`).
- Кастомные атрибуты: урон (`damage`), скорость атаки (`attack_speed`).
- Эффекты при ударе: `on_hit_actions` через `ActionExecutor`.
- Спецспособности: по ПКМ через `use` (задержка `delay`, перезарядка `cooldown`, без патронов).

## 4. Формат config.yml

### items
```yaml
items:
  ammo_545:
    material: IRON_NUGGET
    name: "&7Патроны 5.45x39"
    model: "milrp:ammo_545"
    type: ITEM
    stack_size: 64
    use:
      actions:
        - "[message] &eПатроны получены!"
```

### melee
```yaml
melee:
  tactical_knife:
    material: IRON_SWORD
    name: "&7Тактический нож"
    model: "milrp:tactical_knife"
    damage: 7.0
    attack_speed: 1.6
    on_hit_actions:
      - "[effect] GLOWING:5:0"
      - "[launch] 0.5"
    cooldown: 10
```

### blocks
```yaml
blocks:
  docs_box:
    name: "&eКоробка с документами"
    model: "milrp:docs_box"
    action: "MENU"
    menu_items: ["doc_book"]
    rows: 3
    hits: 3
```

### weapons
```yaml
weapons:
  ak74:
    material: IRON_HORSE_ARMOR
    name: "&6АК-74"
    model: "milrp:ak74"
    aim_model: "milrp:ak74_aim"
    ammo_id: "ammo_545"
    mag_size: 30
    reload_time: 2.5
    fire_rate: 3
    damage: 6.5
    headshot_multiplier: 1.8
    range: 80.0
    spread: 0.03
    aim_spread: 0.005
    bullet_speed: 1.5
    bullet_gravity: false
    bullet_model: "milrp:bullet_545"
    on_hit_actions:
      - "[particle] REDSTONE:10"
```

## 5. Регистрация событий

```java
// В MilRPItems.onEnable():
server.getPluginManager().registerEvents(blockListener, this);
server.getPluginManager().registerEvents(itemUseListener, this);
server.getPluginManager().registerEvents(menuListener, this);
server.getPluginManager().registerEvents(gunListener, this);
```

## 6. Рекомендации по производительности

- Все данные загружаются один раз при старте и хранятся в кэше (`Map<String, T>`).
- Во время игры (`onUse`, `onShoot`, `onHit`) **никаких обращений к `getConfig()`**.
- Кастомные сущности (`ItemDisplay`) удаляются в основном потоке (`runTask`).
- Сохранение хранилищ (`saveStorage`) происходит асинхронно или в основном потоке, но без блокировки.
