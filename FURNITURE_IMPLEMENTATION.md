# Реализация мебели нестандартного размера

## Обзор

Реализована механика для создания мебели нестандартного размера с использованием Interaction-сущностей (Paper API 26.4).

## Ключевые принципы

1. **Использование чистого Paper API 26.4** - ни NMS, ни кастомные сущности от Entity
2. **Interaction-сущности для хитбоксов** - методы `setInteractionWidth()` и `setInteractionHeight()`
3. **Визуал через ItemDisplay** - стандартный подход с масштабом 1.002f
4. **Обработка кликов** - `PlayerInteractEntityEvent` (ПКМ) и `EntityDamageByEntityEvent` (ЛКМ)

## Архитектура

### Пакет `com.milrp.furniture`

```
src/main/java/com/milrp/furniture/
├── FurnitureManager.java        # Менеджер создания мебели
├── FurnitureEntity.java         # Базовый класс для сущностей
├── FurnitureListener.java       # Слушатель взаимодействий
├── SeatEntity.java              # Реализация скамейки
├── TableEntity.java             # Реализация стола
└── FurnitureManager.java        # (дубликат - будет исправлен)
```

### Классы

#### FurnitureManager
- Создание мебели: `createFurniture()`, `createSeat()`, `createTable()`, `createCabinet()`
- Получение размеров: `getFurnitureDimensions()`
- Получение типа: `getFurnitureType()`
- Проверка мебели: `isFurniture()`

#### FurnitureEntity
- Базовый класс для кастомных сущностей
- Методы: `onInteract()`, `onDamage()`, `update()`
- Поддержка взаимодействий через Interaction-сущности

#### FurnitureListener
- Обработка `PlayerInteractEntityEvent` (ПКМ)
- Обработка `EntityDamageByEntityEvent` (ЛКМ)
- В зависимости от типа мебели вызывает соответствующий обработчик

## Типы мебели

| Тип | Описание | Размеры |
|-----|----------|---------|
| STANDARD | Обычный блок | 1x1x1 |
| SEAT | Скамейка/сиденье | длина 0.8-3.0, высота 0.45 |
| TABLE | Стол | длина 1.0-4.0, высота 0.8 |
| CABINET | Шкаф/стеллаж | ширина 0.6, высота 1.0-3.0 |

## Конфигурация

### Пример: Длинный стол

```yaml
long_table:
  name: "&6Длинный стол"
  model: "milrp:long_table"
  action: "MENU"
  furniture_type: "TABLE"
  length: 3.0
  rows: 2
  hits: 3
```

### Пример: Широкая скамейка

```yaml
wide_seat:
  name: "&7Широкая скамейка"
  model: "milrp:wide_seat"
  action: "MENU"
  furniture_type: "SEAT"
  length: 2.5
  rows: 2
  hits: 2
```

### Пример: Высокий шкаф

```yaml
tall_cabinet:
  name: "&eВысокий шкаф"
  model: "milrp:tall_cabinet"
  action: "MENU"
  furniture_type: "CABINET"
  height: 2.5
  rows: 3
  hits: 4
```

### Пример: Пользовательская мебель

```yaml
custom_furniture:
  name: "&dПользовательская мебель"
  model: "milrp:custom_furniture"
  action: "MENU"
  furniture_type: "STANDARD"
  width: 1.5
  height: 0.9
  depth: 1.2
  facing: 0
  rows: 2
  hits: 3
```

## Использование в коде

### Создание мебели

```java
// Создание стола
FurnitureManager furnitureManager = plugin.getFurnitureManager();
ItemDisplay table = furnitureManager.createTable(blockData, location, 3.0f);

// Создание скамейки
ItemDisplay seat = furnitureManager.createSeat(blockData, location, 2.5f);

// Создание шкафа
ItemDisplay cabinet = furnitureManager.createCabinet(blockData, location, 2.0f);
```

### Обработка кликов

```java
// ПКМ по Interaction-сущности
@EventHandler
public void onInteract(PlayerInteractEntityEvent e) {
    if (!(e.getRightClicked() instanceof Interaction interaction)) return;
    if (!plugin.isFurniture(interaction)) return;
    
    FurnitureType type = furnitureManager.getFurnitureType(interaction);
    
    switch (type) {
        case SEAT -> handleSeatInteraction(player, interaction);
        case TABLE -> handleTableInteraction(player, interaction);
        // ...
    }
}
```

### Сиденье с посадкой

```java
// При ПКМ по скамейке
interaction.addPassenger(player);
```

## Команды

| Команда | Описание |
|---------|----------|
| `/milrp removeinteraction` | Удаление Interaction-сущностей мебели в радиусе 3 блоков |

## Принципы реализации

### 1. ПКМ по мебели
- Проверка типа мебели через `FurnitureManager.getFurnitureType()`
- В зависимости от типа:
  - SEAT: посадка игрока через `interaction.addPassenger()`
  - TABLE: открытие GUI меню
  - CABINET: открытие хранилища
  - STANDARD: открытие меню

### 2. ЛКМ по мебели
- Удаление мебели через `FurnitureManager.removeFurniture()`
- Очистка физического блока (NOTE_BLOCK)
- Удаление Interaction-сущности

### 3. Физика
- NOTE_BLOCK для коллизии (старый подход, сохранен для обратной совместимости)
- Interaction-сущность для точного хитбокса (новый подход)

## Примечания

1. Все размеры указываются в блоках (1.0 = 1 блок)
2. Минимальные размеры: 0.3 блока по любой оси
3. Максимальная длина для столов: 4.0 блоков
4. Максимальная длина для скамеек: 3.0 блоков
5. Максимальная высота для шкафов: 3.0 блоков

## Файлы проекта

```
src/main/java/com/milrp/
├── furniture/
│   ├── FurnitureManager.java
│   ├── FurnitureEntity.java
│   ├── FurnitureListener.java
│   ├── SeatEntity.java
│   └── TableEntity.java
├── listeners/
│   └── BlockListener.java (обновлен)
├── MilRPItems.java (обновлен)
└── commands/
    └── MilRPCommand.java (обновлен)

src/main/resources/
├── config.yml (обновлен)
└── FURNITURE_GUIDE.md (инструкция)
```

## Тестирование

1. Установить предметы мебели из конфига
2. Проверить ПКМ - открытие меню
3. Проверить ЛКМ - удаление
4. Для скамеек - проверить посадку игрока
5. Для столов - проверить взаимодействие

## Благодарности

Реализация основана на требованиях Paper API 26.4 и стандартной архитектуре MilRPItems.
