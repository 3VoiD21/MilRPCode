# Кастомные текстуры меню (GUI) через заголовки инвентарей

## Обзор

Эта система позволяет создавать кастомные интерфейсы для блоков, меню и хранилищ, используя заголовки инвентарей с кастомными шрифтами.

## Архитектура

### Компоненты

1. **JSON-шрифты** — определяют, какие символы используются и как они отображаются
2. **Текстуры** — PNG-файлы с изображениями (256x256 пикселей)
3. **BlockData** — хранит `title_glyph` для каждого блока
4. **MilRPItems** — применяет кастомные заголовки при открытии меню

### Структура файлов

```
resources/
├── assets/
│   └── minecraft/
│       ├── font/
│       │   └── milrp/
│       │       ├── gui_background.json    # Фон для хранилищ
│       │       ├── gui_frame.json         # Заголовки меню
│       │       ├── catalog_header.json    # Заголовки каталогов
│       │       └── negative_space.json    # Отрицательные пробелы
│       └── textures/
│           └── gui/
│               ├── gui_background.png
│               ├── gui_frame.png
│               └── catalog_header.png
└── EXAMPLE_CONFIG.yml                   # Пример конфигурации
```

## Использование

### 1. Создание JSON-шрифта

Создайте файл в `src/main/resources/assets/minecraft/font/milrp/`:

```json
{
  "providers": [
    {
      "type": "bitmap",
      "file": "milrp/gui_background.png",
      "ascender": 0.0,
      "height": 64.0,
      "chars": ["\uF800", "\uF801", "\uF802"]
    }
  ]
}
```

### 2. Создание текстуры

Создайте PNG-файл в `src/main/resources/assets/minecraft/textures/gui/`:

- Размер: 256x256 пикселей
- Для каждого символа выделяется прямоугольник
- Прозрачный фон (Alpha channel)

### 3. Настройка конфига

Добавьте параметр `title_glyph` в секцию блока:

```yaml
blocks:
  my_block:
    name: "&eМой блок"
    model: "milrp:my_block"
    action: "MENU"
    title_glyph: "my_header"  # Использует \uF810my_header\uF811
```

### 4. Использование в коде

Заголовок автоматически формируется в `MilRPItems.openMenu()` и `openStorage()`:

```java
Component title = Component.text()
    .append(Component.text("\uF810" + titleGlyph + "\uF811")
            .font(Key.key("milrp", "gui_frame"))
            .color(NamedTextColor.WHITE))
    .append(name)
    .build();
```

## Типы глифов

### `gui_background.json` (\uF800-\uF804)
- Используется для фонов хранилищ
- Ширина: до 64 пикселей
- Высота: 64 пикселя

### `gui_frame.json` (\uF810-\uF813)
- Используется для заголовков меню
- Ширина: до 128 пикселей
- Высота: 128 пикселей

### `catalog_header.json` (\uF820-\uF822)
- Используется для заголовков каталогов
- Ширина: до 96 пикселей
- Высота: 96 пикселей

### `negative_space.json` (пробелы)
- Отрицательные значения ширины: -1, -8, -16, -32, -64, -128
- Используется для смещения текста влево

## Ограничения

1. **Максимальная длина заголовка** — ~32 символа (ограничение Minecraft)
2. **Размер текстуры** — 256x256 пикселей (ограничение Minecraft)
3. **Только один шрифт на инвентарь** — нельзя смешивать разные шрифты в одном заголовке

## Примеры

### Военный ящик с фоном и заголовком

```yaml
blocks:
  military_crate:
    name: "&6Военный ящик"
    model: "milrp:military_crate"
    action: "STORAGE"
    rows: 3
    gui_glyph: "storage_bg"      # Фон хранилища
    title_glyph: "crate_header"   # Заголовок
    hits: 5
```

### Терминал с кастомным заголовком

```yaml
blocks:
  terminal_terminal:
    name: "&bТерминал доступа"
    model: "milrp:terminal"
    action: "MENU"
    menu_items: ["access_card"]
    rows: 3
    gui_glyph: "terminal_bg"
    title_glyph: "terminal_header"
    hits: 10
```

### Каталог с кастомным заголовком

Каталог (`/milrp menu`) использует `catalog_header.json` автоматически через `openCatalog()`.

## Тестирование

1. Перезапустите сервер или выполните `/milrp reload`
2. Откройте меню блока: ПКМ по блоку
3. Проверьте наличие кастомного заголовка
4. Проверьте фон хранилища (если action: STORAGE)

## Отладка

### Заголовок не отображается
- Проверьте, что JSON-шрифт существует в `resources/assets/minecraft/font/milrp/`
- Убедитесь, что текстура есть в `resources/assets/minecraft/textures/gui/`
- Проверьте синтаксис JSON-файла

### Текстура не загружается
- Убедитесь, что файл PNG существует
- Проверьте имя файла (чувствительно к регистру)
- Убедитесь, что текстура 256x256 пикселей

## Будущие улучшения

1. Поддержка нескольких слоев текстур (фон + рамка + иконка)
2. Анимированные текстуры через текстур-паки
3. Кастомные шрифты для чата и HUD
4. Поддержка отрицательных пробелов для точного выравнивания
