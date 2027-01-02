package com.milrp.furniture;

import com.milrp.MilRPItems;
import com.milrp.data.BlockData;
import com.milrp.furniture.FurnitureType;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.util.Transformation;
import org.joml.Vector3f;
import org.joml.AxisAngle4f;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.NamespacedKey;

import java.util.UUID;

/**
 * Менеджер мебели нестандартного размера.
 * Использует Interaction-сущности (Paper API 26.4) для кастомных хитбоксов.
 * 
 * ВАЖНО: Всё состояние мебели хранится в PDC сущности Interaction - это единственный источник правды.
 * Мапа furnitureEntities удалена - состояние не хранится в памяти.
 */
public class FurnitureManager {

    private final MilRPItems plugin;

    public FurnitureManager(MilRPItems plugin) {
        this.plugin = plugin;
    }

    /**
     * Создает мебель нестандартного размера с использованием Interaction-сущности.
     * 
     * @param blockData данные блока из конфига
     * @param location место установки
     * @param size размеры (ширина x высота x глубина)
     * @param facing направление (0-3: север, восток, юг, запад)
     * @param offsetX смещение по X
     * @param offsetY смещение по Y
     * @param offsetZ смещение по Z
     * @param scale масштаб модели
     * @return ItemDisplay сущность (визуал)
     */
    public ItemDisplay createFurniture(BlockData blockData, Location location, Vector3f size, int facing, float offsetX, float offsetY, float offsetZ, float scale) {
        if (blockData == null) return null;

        // Нормализация размера: минимальные значения 0.3
        float width = Math.max(0.3f, size.x());
        float height = Math.max(0.3f, size.y());
        float depth = Math.max(0.3f, size.z());

        location.setYaw(facing * 90f);

        // Для SEAT/TABLE/CABINET НЕ ставим NOTE_BLOCK - используем только Interaction + ItemDisplay
        // Базовая точка: центр нижней грани блока (0.5, 0.0, 0.5)

        // Создаем ItemDisplay для визуала
        // Позиция: базовая точка + смещение
        Location displayLoc = location.clone().add(0.5 + offsetX, offsetY, 0.5 + offsetZ);
        
        // Поворот ItemDisplay по направлению взгляда игрока (кратный 90 градусам)
        displayLoc.setYaw(location.getYaw());
        displayLoc.setPitch(location.getPitch());

        String blockId = blockData.id();

        ItemDisplay display = location.getWorld().spawn(displayLoc, ItemDisplay.class, d -> {
            d.setItemStack(plugin.getConfigManager().buildItem(blockId, 1));
            
            // Масштабируем модель с учетом пользовательского масштаба
            d.setTransformation(new Transformation(
                    new Vector3f(0, 0, 0),
                    new AxisAngle4f(0, 0, 0, 1),
                    new Vector3f(scale * 1.002f, scale * 1.002f, scale * 1.002f),
                    new AxisAngle4f(0, 0, 0, 1)
            ));
            
            d.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, "item"), 
                    PersistentDataType.BYTE_ARRAY, 
                    plugin.getConfigManager().buildItem(blockId, 1).serializeAsBytes());
            d.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, "block_id"), 
                    PersistentDataType.STRING, 
                    blockId);
            d.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, "furniture_width"), 
                    PersistentDataType.FLOAT, 
                    width);
            d.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, "furniture_height"), 
                    PersistentDataType.FLOAT, 
                    height);
            d.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, "furniture_depth"), 
                    PersistentDataType.FLOAT, 
                    depth);
        });

        // Создаем Interaction-сущность для кастомного хитбокса
        // Позиция: базовая точка + смещение по Y (высота - для того чтобы хитбокс совпадал с моделью)
        // Interaction и ItemDisplay теперь в одной точке: центр мебели
        Location interactionLoc = location.clone().add(0.5 + offsetX, offsetY + height, 0.5 + offsetZ);
        interactionLoc.setYaw(facing * 90f);
        
        Interaction interaction = location.getWorld().spawn(interactionLoc, Interaction.class, i -> {
            i.setInteractionWidth(width);
            i.setInteractionHeight(height);
            
            i.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, "block_id"), 
                    PersistentDataType.STRING, 
                    blockId);
            i.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, "furniture_type"), 
                    PersistentDataType.STRING, 
                    FurnitureType.STANDARD.name());
            i.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, "furniture_width"), 
                    PersistentDataType.FLOAT, 
                    width);
            i.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, "furniture_height"), 
                    PersistentDataType.FLOAT, 
                    height);
            // Добавляем UUID ItemDisplay для поиска после перезапуска
            i.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, "display_uuid"), 
                    PersistentDataType.STRING, 
                    String.valueOf(display.getUniqueId()));
        });

        return display;
    }

    /**
     * Перегрузка createFurniture без дополнительных параметров (для обратной совместимости).
     */
    public ItemDisplay createFurniture(BlockData blockData, Location location, Vector3f size, int facing) {
        return createFurniture(blockData, location, size, facing, 0.0f, 0.0f, 0.0f, 1.0f);
    }

    /**
     * Создает скамейку/сиденье с использованием Interaction-сущности.
     * 
     * @param blockData данные блока
     * @param location место установки
     * @param length длина скамейки
     * @return ItemDisplay сущность
     */
    public ItemDisplay createSeat(BlockData blockData, Location location, float length) {
        if (blockData == null) return null;
        
        float width = Math.max(0.8f, Math.min(length, 3.0f)); // 0.8-3.0 блоков
        float height = 0.45f; // Низкое сиденье
        float depth = 0.6f; // Глубина сиденья
        
        // Получаем параметры смещения и масштаба из конфига
        org.bukkit.configuration.ConfigurationSection blockSec = 
            plugin.getConfig().getConfigurationSection("blocks." + blockData.id());
        float offsetX = blockSec != null ? (float) blockSec.getDouble("offset_x", 0.0) : 0.0f;
        float offsetY = blockSec != null ? (float) blockSec.getDouble("offset_y", 0.0) : 0.0f;
        float offsetZ = blockSec != null ? (float) blockSec.getDouble("offset_z", 0.0) : 0.0f;
        float scale = blockSec != null ? (float) blockSec.getDouble("scale", 1.0) : 1.0f;
        
        ItemDisplay display = createFurniture(blockData, location, new Vector3f(width, height, depth), 0, offsetX, offsetY, offsetZ, scale);
        
        if (display != null) {
            display.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, "furniture_type"), 
                    PersistentDataType.STRING, 
                    FurnitureType.SEAT.name());
            
            // Находим связанную Interaction-сущность
            String interactionId = display.getPersistentDataContainer().get(
                    new NamespacedKey(plugin, "interaction_id"), PersistentDataType.STRING);
            if (interactionId != null) {
                UUID uuid = UUID.fromString(interactionId);
                Interaction interaction = (Interaction) display.getWorld().getEntity(uuid);
                if (interaction != null) {
                    interaction.getPersistentDataContainer().set(
                            new NamespacedKey(plugin, "furniture_type"), 
                            PersistentDataType.STRING, 
                            FurnitureType.SEAT.name());
                    // Обновляем display_uuid в случае, если он не был установлен
                    if (interaction.getPersistentDataContainer().get(
                            new NamespacedKey(plugin, "display_uuid"), PersistentDataType.STRING) == null) {
                        interaction.getPersistentDataContainer().set(
                                new NamespacedKey(plugin, "display_uuid"), 
                                PersistentDataType.STRING, 
                                String.valueOf(display.getUniqueId()));
                    }
                }
            }
        }
        
        return display;
    }

    /**
     * Создает длинный стол с использованием Interaction-сущности.
     * 
     * @param blockData данные блока
     * @param location место установки
     * @param length длина стола
     * @return ItemDisplay сущность
     */
    public ItemDisplay createTable(BlockData blockData, Location location, float length) {
        if (blockData == null) return null;
        
        float width = Math.max(1.0f, Math.min(length, 4.0f)); // 1.0-4.0 блоков
        float height = 0.8f; // Высота стола
        float depth = 0.8f; // Глубина стола
        
        // Получаем параметры смещения и масштаба из конфига
        org.bukkit.configuration.ConfigurationSection blockSec = 
            plugin.getConfig().getConfigurationSection("blocks." + blockData.id());
        float offsetX = blockSec != null ? (float) blockSec.getDouble("offset_x", 0.0) : 0.0f;
        float offsetY = blockSec != null ? (float) blockSec.getDouble("offset_y", 0.0) : 0.0f;
        float offsetZ = blockSec != null ? (float) blockSec.getDouble("offset_z", 0.0) : 0.0f;
        float scale = blockSec != null ? (float) blockSec.getDouble("scale", 1.0) : 1.0f;
        
        ItemDisplay display = createFurniture(blockData, location, new Vector3f(width, height, depth), 0, offsetX, offsetY, offsetZ, scale);
        
        if (display != null) {
            display.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, "furniture_type"), 
                    PersistentDataType.STRING, 
                    FurnitureType.TABLE.name());
            
            // Обновляем Interaction-сущность
            String interactionId = display.getPersistentDataContainer().get(
                    new NamespacedKey(plugin, "interaction_id"), PersistentDataType.STRING);
            if (interactionId != null) {
                UUID uuid = UUID.fromString(interactionId);
                Interaction interaction = (Interaction) display.getWorld().getEntity(uuid);
                if (interaction != null) {
                    interaction.getPersistentDataContainer().set(
                            new NamespacedKey(plugin, "furniture_type"), 
                            PersistentDataType.STRING, 
                            FurnitureType.TABLE.name());
                    // Обновляем display_uuid в случае, если он не был установлен
                    if (interaction.getPersistentDataContainer().get(
                            new NamespacedKey(plugin, "display_uuid"), PersistentDataType.STRING) == null) {
                        interaction.getPersistentDataContainer().set(
                                new NamespacedKey(plugin, "display_uuid"), 
                                PersistentDataType.STRING, 
                                String.valueOf(display.getUniqueId()));
                    }
                }
            }
        }
        
        return display;
    }

    /**
     * Создает узкий шкаф/стеллаж с использованием Interaction-сущности.
     * 
     * @param blockData данные блока
     * @param location место установки
     * @param height высота шкафа
     * @return ItemDisplay сущность
     */
    public ItemDisplay createCabinet(BlockData blockData, Location location, float height) {
        if (blockData == null) return null;
        
        float width = 0.6f; // Узкий
        float h = Math.max(1.0f, Math.min(height, 3.0f)); // 1.0-3.0 блоков
        float depth = 0.5f; // Мелкий
        int facing = 0; // Фиксированное направление для шкафов
        
        // Получаем параметры смещения и масштаба из конфига
        org.bukkit.configuration.ConfigurationSection blockSec = 
            plugin.getConfig().getConfigurationSection("blocks." + blockData.id());
        float offsetX = blockSec != null ? (float) blockSec.getDouble("offset_x", 0.0) : 0.0f;
        float offsetY = blockSec != null ? (float) blockSec.getDouble("offset_y", 0.0) : 0.0f;
        float offsetZ = blockSec != null ? (float) blockSec.getDouble("offset_z", 0.0) : 0.0f;
        float scale = blockSec != null ? (float) blockSec.getDouble("scale", 1.0) : 1.0f;
        
        ItemDisplay display = createFurniture(blockData, location, new Vector3f(width, h, depth), facing, offsetX, offsetY, offsetZ, scale);
        
        if (display != null) {
            display.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, "furniture_type"), 
                    PersistentDataType.STRING, 
                    FurnitureType.CABINET.name());
            
            // Обновляем Interaction-сущность
            String interactionId = display.getPersistentDataContainer().get(
                    new NamespacedKey(plugin, "interaction_id"), PersistentDataType.STRING);
            if (interactionId != null) {
                UUID uuid = UUID.fromString(interactionId);
                Interaction interaction = (Interaction) display.getWorld().getEntity(uuid);
                if (interaction != null) {
                    interaction.getPersistentDataContainer().set(
                            new NamespacedKey(plugin, "furniture_type"), 
                            PersistentDataType.STRING, 
                            FurnitureType.CABINET.name());
                    // Обновляем display_uuid в случае, если он не был установлен
                    if (interaction.getPersistentDataContainer().get(
                            new NamespacedKey(plugin, "display_uuid"), PersistentDataType.STRING) == null) {
                        interaction.getPersistentDataContainer().set(
                                new NamespacedKey(plugin, "display_uuid"), 
                                PersistentDataType.STRING, 
                                String.valueOf(display.getUniqueId()));
                    }
                }
            }
        }
        
        return display;
    }

    /**
     * Получает размеры мебели по ItemDisplay.
     */
    public FurnitureDimensions getFurnitureDimensions(org.bukkit.entity.Entity entity) {
        if (entity == null) {
            return FurnitureDimensions.STANDARD;
        }
        
        var pdc = entity.getPersistentDataContainer();
        float width = pdc.getOrDefault(
                new NamespacedKey(plugin, "furniture_width"),
                PersistentDataType.FLOAT, 1.0f);
        float height = pdc.getOrDefault(
                new NamespacedKey(plugin, "furniture_height"),
                PersistentDataType.FLOAT, 1.0f);
        float depth = pdc.getOrDefault(
                new NamespacedKey(plugin, "furniture_depth"),
                PersistentDataType.FLOAT, 1.0f);
        
        return new FurnitureDimensions(width, height, depth);
    }

    /**
     * Получает тип мебели.
     */
    public FurnitureType getFurnitureType(org.bukkit.entity.Entity entity) {
        if (entity == null) {
            return FurnitureType.STANDARD;
        }
        
        var pdc = entity.getPersistentDataContainer();
        String typeStr = pdc.get(
                new NamespacedKey(plugin, "furniture_type"),
                PersistentDataType.STRING);
        
        if (typeStr == null) return FurnitureType.STANDARD;
        
        try {
            return FurnitureType.valueOf(typeStr);
        } catch (IllegalArgumentException e) {
            return FurnitureType.STANDARD;
        }
    }

    /**
     * Проверяет, является ли сущность кастумной мебелью.
     */
    public boolean isFurniture(org.bukkit.entity.Entity entity) {
        if (entity == null) return false;
        var pdc = entity.getPersistentDataContainer();
        return pdc.has(new NamespacedKey(plugin, "furniture_type")) || 
               pdc.has(new NamespacedKey(plugin, "block_id"));
    }

    /**
     * Удаление мебели.
     */
    public void removeFurniture(org.bukkit.entity.Entity entity) {
        if (entity == null || !entity.isValid()) return;
        
        // Получаем Interaction-сущность
        var pdc = entity.getPersistentDataContainer();
        String interactionId = pdc.get(new NamespacedKey(plugin, "interaction_id"), PersistentDataType.STRING);
        
        if (interactionId != null) {
            UUID uuid = UUID.fromString(interactionId);
            org.bukkit.entity.Entity interaction = entity.getWorld().getEntity(uuid);
            if (interaction != null) {
                interaction.remove();
            }
        }
        
        // Удаляем ItemDisplay
        entity.remove();
        
        // Очищаем физический блок
        Location loc = entity.getLocation().clone().add(0, -0.5, 0);
        loc.getBlock().setType(Material.AIR);
    }

    /**
     * Размеры мебели.
     */
    public static class FurnitureDimensions {
        private final float width;
        private final float height;
        private final float depth;

        public FurnitureDimensions(float width, float height, float depth) {
            this.width = width;
            this.height = height;
            this.depth = depth;
        }

        public float width() { return width; }
        public float height() { return height; }
        public float depth() { return depth; }

        public static final FurnitureDimensions STANDARD = new FurnitureDimensions(1.0f, 1.0f, 1.0f);
        public static final FurnitureDimensions SEAT = new FurnitureDimensions(1.0f, 0.45f, 0.6f);
        public static final FurnitureDimensions TABLE = new FurnitureDimensions(2.0f, 0.8f, 0.8f);
        public static final FurnitureDimensions CABINET = new FurnitureDimensions(0.6f, 2.0f, 0.5f);
    }
}
