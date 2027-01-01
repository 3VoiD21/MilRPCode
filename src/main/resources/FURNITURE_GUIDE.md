# Руководство по использованию мебели нестандартного размера

## Обзор

Плагин MilRPItems поддерживает создание мебели нестандартного размера с использованием Interaction-сущностей (Paper API 26.4).

## Архитектура

### Классы мебели

1. **FurnitureManager** - основной менеджер создания и управления мебелью
2. **FurnitureEntity** - базовый класс для кастомных сущностей мебели
3. **FurnitureListener** - слушатель взаимодействий с мебелью
4. **SeatEntity** - реализация для скамеек/сидений
5. **TableEntity** - реализация для столов

### Типы мебели

1. **STANDARD** - стандартный блок (1x1x1)
2. **SEAT** - скамейка/сиденье (низкое, высота ~0.45 блока)
3. **TABLE** - стол (широкое, низкое, высота ~0.8 блока)
4. **CABINET** - шкаф/стеллаж (высокое, узкое)

## Настройка в config.yml

### Скамейка (SEAT)

```yaml
long_seat:
  name: "&7Длинная скамейка"
  model: "milrp:long_seat"
  action: "MENU"
  furniture_type: "SEAT"
  length: 2.5  # Длина скамейки (0.8-3.0 блоков)
  rows: 2
  hits: 3
```

### Стол (TABLE)

```yaml
dining_table:
  name: "&6Обеденный стол"
  model: "milrp:dining_table"
  action: "MENU"
  furniture_type: "TABLE"
  length: 3.0  # Длина стола (1.0-4.0 блоков)
  rows: 2
  hits: 3
```

### Шкаф (CABINET)

```yaml
tall_cabinet:
  name: "&eВысокий шкаф"
  model: "milrp:tall_cabinet"
  action: "MENU"
  furniture_type: "CABINET"
  height: 2.5  # Высота шкафа (1.0-3.0 блоков)
  rows: 3
  hits: 4
```

### Пользовательская мебель (STANDARD)

```yaml
custom_furniture:
  name: "&dПользовательская мебель"
  model: "milrp:custom_furniture"
  action: "MENU"
  furniture_type: "STANDARD"
  width: 1.5   # Ширина (минимум 0.3)
  height: 0.9  # Высота (минимум 0.3)
  depth: 1.2   # Глубина (минимум 0.3)
  facing: 0    # Направление (0-3: север, восток, юг, запад)
  rows: 2
  hits: 3
```

## Механики взаимодействия

### ПКМ (Правый клик)
- Открывает GUI-меню мебели
- Для скамеек: садится на скамейку
- Для столов: взаимодействует с предметами на столе

### ЛКМ (Левый клик)
- Удаляет мебель
- Для скамеек: выбрасывает сидящего игрока

## Использование в коде

### Создание мебели программно

```java
Location loc = player.getLocation();
BlockData data = configManager.getBlock("long_table");

// Создать стол
ItemDisplay display = furnitureManager.createTable(data, loc, 3.0f);

// Создать скамейку
ItemDisplay seat = furnitureManager.createSeat(data, loc, 2.5f);

// Создать шкаф
ItemDisplay cabinet = furnitureManager.createCabinet(data, loc, 2.0f);
```

### Получение размеров мебели

```java
FurnitureDimensions dimensions = furnitureManager.getFurnitureDimensions(entity);
float width = dimensions.width();
float height = dimensions.height();
float depth = dimensions.depth();
```

### Получение типа мебели

```java
FurnitureType type = furnitureManager.getFurnitureType(entity);
// type == FurnitureType.SEAT
// type == FurnitureType.TABLE
// type == FurnitureType.CABINET
```

## Правила разработки

1. **Никогда не используйте NMS (net.minecraft)** - только чистый Paper API 26.4
2. **Используйте Interaction-сущности** для кастомных хитбоксов (setInteractionWidth, setInteractionHeight)
3. **Визуал через ItemDisplay** с масштабом 1.002f
4. **Обработка кликов через PlayerInteractEntityEvent** (ПКМ) и EntityDamageByEntityEvent (ЛКМ)
5. **Сиденья через passenger-систему** (interaction.addPassenger(player))

## Структура проекта

```
src/main/java/com/milrp/furniture/
├── FurnitureManager.java      # Менеджер создания мебели
├── FurnitureEntity.java       # Базовый класс сущности
├── FurnitureListener.java     # Слушатель взаимодействий
├── SeatEntity.java            # Реализация скамейки
├── TableEntity.java           # Реализация стола
└── FurnitureManager.java      # Дополнительные типы мебели
```

## Примеры использования

### Пример 1: Скамейка с посадкой

```java
// Создание скамейки
ItemDisplay seat = furnitureManager.createSeat(blockData, location, 2.5f);

// ПКМ по скамейке - игрок садится
Player player = event.getPlayer();
seat.getInteraction().addPassenger(player);
```

### Пример 2: Стол с GUI

```java
// Создание стола
ItemDisplay table = furnitureManager.createTable(blockData, location, 3.0f);

// ПКМ по столу - открытие GUI
plugin.openMenu(player, table.getInteraction(), blockId);
```

### Пример 3: Шкаф с хранилищем

```java
// Создание шкафа
ItemDisplay cabinet = furnitureManager.createCabinet(blockData, location, 2.5f);

// ПКМ по шкафу - открытие хранилища
plugin.openStorage(player, cabinet.getInteraction(), blockId);
```

## Примечания

1. Все размеры указываются в блоках (1.0 = 1 блок)
2. Минимальные размеры: 0.3 блока по любой оси
3. Максимальная длина для столов: 4.0 блоков
4. Максимальная длина для скамеек: 3.0 блоков
5. Максимальная высота для шкафов: 3.0 блоков
