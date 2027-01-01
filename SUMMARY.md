# Итоговая документация: Мебель нестандартного размера

## Реализовано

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

### Механики

- **ПКМ (Правый клик)** - открытие GUI-меню, посадка на скамейку
- **ЛКМ (Левый клик)** - удаление мебели

### Команды

- `/milrp removeinteraction` - удаление Interaction-сущностей мебели

## Архитектура

### Используемые технологии

- Paper API 26.4 (чистый API, без NMS)
- Interaction-сущности для кастомных хитбоксов
- ItemDisplay для визуала
- PersistentDataContainer для хранения данных
- EntityPassengerEvent для посадки игроков

### Структура файлов

```
src/main/java/com/milrp/
├── furniture/
│   ├── FurnitureManager.java      # Менеджер создания мебели
│   ├── FurnitureEntity.java       # Базовый класс для сущностей
│   ├── FurnitureListener.java     # Слушатель взаимодействий
│   ├── SeatEntity.java            # Реализация скамейки
│   └── TableEntity.java           # Реализация стола
├── listeners/
│   └── BlockListener.java         # Обновлен для поддержки мебели
├── MilRPItems.java                # Обновлен для поддержки мебели
└── commands/
    └── MilRPCommand.java          # Обновлен для команд

src/main/resources/
├── config.yml                     # Добавлены примеры мебели
└── FURNITURE_GUIDE.md             # Руководство по использованию
```

## Принципы реализации

1. **Никогда не использовать NMS** - только чистый Paper API 26.4
2. **Interaction-сущности** для кастомных хитбоксов (setInteractionWidth, setInteractionHeight)
3. **Визуал через ItemDisplay** с масштабом 1.002f
4. **Обработка кликов** через PlayerInteractEntityEvent (ПКМ) и EntityDamageByEntityEvent (ЛКМ)
5. **Для сидений** - посадка игрока через interaction.addPassenger(player)

## Конфигурация

### Скамейка (SEAT)
```yaml
long_seat:
  name: "&7Длинная скамейка"
  furniture_type: "SEAT"
  length: 2.5
```

### Стол (TABLE)
```yaml
dining_table:
  name: "&6Обеденный стол"
  furniture_type: "TABLE"
  length: 3.0
```

### Шкаф (CABINET)
```yaml
tall_cabinet:
  name: "&eВысокий шкаф"
  furniture_type: "CABINET"
  height: 2.5
```

### Пользовательская мебель (STANDARD)
```yaml
custom_furniture:
  name: "&dПользовательская мебель"
  furniture_type: "STANDARD"
  width: 1.5
  height: 0.9
  depth: 1.2
```

## Использование в коде

### Создание мебели
```java
ItemDisplay table = furnitureManager.createTable(blockData, location, 3.0f);
ItemDisplay seat = furnitureManager.createSeat(blockData, location, 2.5f);
```

### Обработка кликов
```java
@EventHandler
public void onInteract(PlayerInteractEntityEvent e) {
    if (!(e.getRightClicked() instanceof Interaction interaction)) return;
    if (!plugin.isFurniture(interaction)) return;
    
    FurnitureType type = furnitureManager.getFurnitureType(interaction);
    
    switch (type) {
        case SEAT -> handleSeatInteraction(player, interaction);
        case TABLE -> handleTableInteraction(player, interaction);
    }
}
```

## Примечания

1. Все размеры указываются в блоках (1.0 = 1 блок)
2. Минимальные размеры: 0.3 блока по любой оси
3. Максимальная длина для столов: 4.0 блоков
4. Максимальная длина для скамеек: 3.0 блоков
5. Максимальная высота для шкафов: 3.0 блоков

## Документация

- **FURNITURE_IMPLEMENTATION.md** - подробное описание реализации
- **FURNITURE_GUIDE.md** - руководство по использованию
