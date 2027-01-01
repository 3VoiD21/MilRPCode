# Система кастомных иконок через глифы шрифта

## Описание

Система позволяет отображать кастомные иконки (пиктограммы) в чате, HUD и TabList с помощью кастомных шрифтов Minecraft.

## Архитектура

### Компоненты

1. **GlyphManager** (`com.milrp.glyphs.GlyphManager`)
   - Главный класс для управления глифами
   - Генерирует Unicode глифы из ID предметов
   - Предоставляет шрифты для разных целей (чат, HUD, иконки)

2. **ChatListener** (`com.milrp.listeners.ChatListener`)
   - Обрабатывает чат-сообщения
   - Заменяет теги `[icon:xxx]` на кастомные иконки
   - Использует кастомный шрифт при отправке

3. **HUDListener** (`com.milrp.listeners.HUDListener`)
   - Обновляет HUD при входе/выходе игроков
   - Готов к расширению для отображения здоровья, брони, патронов

4. **IconAPI** (`com.milrp.api.IconAPI`)
   - Публичный API для работы с иконками
   - Позволяет регистрировать новые иконки программно
   - Доступен другим плагинам

5. **IconCommand** (`com.milrp.commands.IconCommand`)
   - Команда `/icon` для управления иконками
   - Подкоманда `/milrp icon` также доступна

### Структура конфига шрифтов

Кастомные шрифты размещаются в:
```
resources/assets/minecraft/font/milrp/
```

Каждый шрифт имеет JSON файл с описанием:
```json
{
  "providers": [
    {
      "type": "bitmap",
      "file": "milrp/icons.png",
      "ascender": 12,
      "height": 14,
      "chars": ["\uE000"]
    }
  ]
}
```

### Unicode глифы

Глифы генерируются автоматически на основе ID предметов:
- Иконки: `\uE010` - `\uE010 + n`
- HUD: `\uE020` - `\uE020 + n`
- Гильдии: `\uE000` - `\uE000 + n`

## Использование

### В чате

Используйте теги `[icon:xxx]` в сообщениях:
```
[icon:ammo_545] Получены патроны 5.45x39
[icon:tactical_knife] Вы использовали тактический нож
```

### В коде

```java
// Использование IconAPI
IconAPI iconAPI = plugin.getIconAPI();

// Получить глиф для иконки
String glyph = iconAPI.getIconGlyph("ammo_545");

// Отправить сообщение с иконкой
player.sendMessage(glyph + " Ваше сообщение");

// Форматирование сообщения
String formatted = iconAPI.formatWithIcons("[icon:ammo_545] Вы получили патроны!");
player.sendMessage(formatted);
```

### Команда /icon

```
/icon reload - Перезагрузить иконки
/icon list - Показать список иконок
/icon register <icon_id> - Зарегистрировать новую иконку
```

## Добавление новых иконок

1. Создайте PNG файл с иконкой в `resources/assets/minecraft/font/milrp/`
2. Создайте JSON файл с описанием шрифта
3. Перезагрузите плагин или используйте `/icon reload`

## Примеры

### Патроны
```
[icon:ammo_545] 5.45x39 патроны
[icon:ammo_556] 5.56x45 патроны  
[icon:ammo_9mm] 9x19 патроны
```

### Оружие
```
[icon:ak74] АК-74
[icon:magpul_pdr] Magpul PDR
[icon:m9] M9
```

### Холодное оружие
```
[icon:tactical_knife] Тактический нож
```

### Блоки
```
[icon:terminal] Терминал
[icon:box] Ящик
```

### HUD индикаторы
```
[icon:health_pip] 100 HP
[icon:ammo_pip] 30/30
```

## Настройка

### Конфиг.yml

```yaml
blocks:
  terminal:
    name: "&aТерминал"
    model: "milrp:terminal"
    action: "MENU"
    gui_glyph: "\uE202"
    ...
```

### Глобальные настройки

В `config.yml` можно указать `gui_glyph` для каждого блока:
- `gui_glyph`: Unicode символ для отображения в названии GUI

## API для плагинов

```java
// Получение API
IconAPI iconAPI = plugin.getIconAPI();

// Регистрация иконки
boolean success = iconAPI.registerIcon("my_icon", null);

// Получение глифа
String glyph = iconAPI.getIconGlyph("my_icon");

// Форматирование сообщения
String formatted = iconAPI.formatWithIcons("[icon:my_icon] Сообщение");

// Отправка сообщения с иконкой
iconAPI.sendMessageWithIcon(player, "Сообщение", "icon_id");
```

## Технические детали

### Загрузка шрифтов

Шрифты загружаются автоматически при старте плагина через `registerIconsFromConfig()`.

### Кэширование

Глифы кэшируются в `iconCache` Map для быстрого доступа.

### Перезагрузка

При перезагрузке конфига (`/milrp reload`) иконки также перезагружаются.

### Очистка

При отключении плагина кэш очищается в `onDisable()`.

## Поддержка

Для расширения системы иконок:
1. Добавьте JSON файлы для новых иконок
2. Перезагрузите плагин
3. Используйте `/icon list` для проверки

## Примечания

- Глифы генерируются автоматически, но можно указать конкретный Unicode символ
- PNG файлы должны быть в правильном формате (16x16 или 32x32)
- Шрифты работают только в чате и HUD (не в ItemNames)
