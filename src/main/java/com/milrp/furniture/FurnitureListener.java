package com.milrp.furniture;

import com.milrp.MilRPItems;
import com.milrp.data.BlockData;
import com.milrp.furniture.FurnitureType;
import com.milrp.managers.ConfigManager;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.NamespacedKey;

/**
 * Слушатель взаимодействий с кастомной мебелью.
 * Использует PlayerInteractEntityEvent для ПКМ и EntityDamageByEntityEvent для ЛКМ.
 */
public class FurnitureListener implements Listener {

    private final MilRPItems plugin;
    private final FurnitureManager furnitureManager;
    private final ConfigManager configManager;

    public FurnitureListener(MilRPItems plugin, FurnitureManager furnitureManager) {
        this.plugin = plugin;
        this.furnitureManager = furnitureManager;
        this.configManager = plugin.getConfigManager();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerInteractEntity(PlayerInteractEntityEvent e) {
        // Проверяем, что клик был рукой и правый клик
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (e.isCancelled()) return;

        Player player = e.getPlayer();
        Entity entity = e.getRightClicked();

        // Проверяем, является ли сущность Interaction-сущностью мебели
        if (!(entity instanceof Interaction interaction)) return;

        // Проверяем, что это наша мебель
        if (!plugin.isFurniture(entity)) return;

        e.setCancelled(true);

        // Получаем тип мебели
        FurnitureType type = furnitureManager.getFurnitureType(entity);

        // Обработка взаимодействия в зависимости от типа
        switch (type) {
            case SEAT -> handleSeatInteraction(player, interaction);
            case TABLE -> handleTableInteraction(player, interaction);
            case CABINET -> handleCabinetInteraction(player, interaction);
            default -> handleStandardInteraction(player, interaction);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityDamage(EntityDamageByEntityEvent e) {
        // Проверяем, что удар нанесен игроком
        if (!(e.getDamager() instanceof Player player)) return;

        Entity entity = e.getEntity();

        // Проверяем, является ли сущность Interaction-сущностью мебели
        if (!(entity instanceof Interaction interaction)) return;

        // Проверяем, что это наша мебель
        if (!plugin.isFurniture(entity)) return;

        e.setCancelled(true);

        // Получаем тип мебели
        FurnitureType type = furnitureManager.getFurnitureType(entity);

        // Обработка удара в зависимости от типа
        // Все типы мебели защищены от разрушения ударами - только через демонтаж в GUI
        // Пустые обработчики для подавления логики удаления
    }

    /**
     * Обработка ПКМ по скамейке (сиденью).
     * Игрок садится на скамейку при ПКМ.
     * Для открытия меню демонтажа используйте админ-команды или специальные действия.
     */
    private void handleSeatInteraction(Player player, Interaction interaction) {
        // Проверяем, есть ли зарегистрированная сущность для этой Interaction
        FurnitureEntity entity = furnitureManager.getFurnitureEntity(interaction.getUniqueId());

        if (entity == null) {
            // Создаем новый объект скамейки
            FurnitureEntity seat = new SeatEntity(interaction, interaction.getInteractionWidth());
            furnitureManager.registerFurnitureEntity(seat);
            seat.onInteract(player);
        } else {
            entity.onInteract(player);
        }
    }

    /**
     * Обработка ПКМ по столу.
     * Открывает меню демонтажа.
     */
    private void handleTableInteraction(Player player, Interaction interaction) {
        String blockId = interaction.getPersistentDataContainer().get(
                new NamespacedKey(plugin, "block_id"), PersistentDataType.STRING);

        if (blockId != null) {
            BlockData data = configManager.getBlock(blockId);
            if (data != null) {
                plugin.openMenu(player, interaction, blockId);
            }
        }
    }

    /**
     * Обработка ЛКМ по столу.
     * Столы нельзя ломать ударами - только через демонтаж в GUI.
     */
    private void handleTableDamage(Player player, Interaction interaction, double damage) {
        // Столы нельзя ломать ударами - только через демонтаж в GUI
    }

    /**
     * Обработка ПКМ по шкафу.
     * Открывает меню демонтажа.
     */
    private void handleCabinetInteraction(Player player, Interaction interaction) {
        String blockId = interaction.getPersistentDataContainer().get(
                new NamespacedKey(plugin, "block_id"), PersistentDataType.STRING);

        if (blockId != null) {
            BlockData data = configManager.getBlock(blockId);
            if (data != null) {
                plugin.openMenu(player, interaction, blockId);
            }
        }
    }

    /**
     * Обработка ЛКМ по шкафу.
     * Шкафы нельзя ломать ударами - только через демонтаж в GUI.
     */
    private void handleCabinetDamage(Player player, Interaction interaction, double damage) {
        // Шкафы нельзя ломать ударами - только через демонтаж в GUI
    }

    /**
     * Обработка ПКМ по стандартной мебели.
     * Открывает меню демонтажа.
     */
    private void handleStandardInteraction(Player player, Interaction interaction) {
        String blockId = interaction.getPersistentDataContainer().get(
                new NamespacedKey(plugin, "block_id"), PersistentDataType.STRING);

        if (blockId != null) {
            BlockData data = configManager.getBlock(blockId);
            if (data != null) {
                plugin.openMenu(player, interaction, blockId);
            }
        }
    }

    /**
     * Обработка ЛКМ по стандартной мебели.
     * Стандартную мебель нельзя ломать ударами - только через демонтаж в GUI.
     */
    private void handleStandardDamage(Player player, Interaction interaction, double damage) {
        // Стандартную мебель нельзя ломать ударами - только через демонтаж в GUI
    }
}
