package com.milrp.listeners;

import com.milrp.MilRPItems;
import com.milrp.data.BlockData;
import com.milrp.furniture.FurnitureManager;
import com.milrp.managers.ConfigManager;
import com.milrp.MilRPItems.Storage;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.util.Transformation;
import org.joml.Vector3f;
import org.joml.AxisAngle4f;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public class BlockListener implements Listener {

    private final MilRPItems plugin;
    private final ConfigManager configManager;
    private final FurnitureManager furnitureManager;

    public BlockListener(MilRPItems plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.furnitureManager = new FurnitureManager(plugin);
    }
    
    public FurnitureManager getFurnitureManager() {
        return furnitureManager;
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        ItemStack current = e.getItemInHand();
        String id = plugin.getBlockId(current);
        if (id == null) return;

        e.setCancelled(true);
        Player p = e.getPlayer();
        EquipmentSlot slot = e.getHand();

        if (!e.getBlockPlaced().getWorld().getNearbyEntities(
                e.getBlockPlaced().getBoundingBox().expand(-0.1),
                en -> en.getPersistentDataContainer().has(
                        new NamespacedKey(plugin, "block_id"), PersistentDataType.STRING))
                .isEmpty() || !e.getBlockPlaced().getWorld().getNearbyEntities(
                e.getBlockPlaced().getLocation().add(0.5, 0.5, 0.5), 0.4, 0.4, 0.4,
                en -> en.getPersistentDataContainer().has(
                        new NamespacedKey(plugin, "block_id"), PersistentDataType.STRING))
                .isEmpty()) return;

        Location loc = e.getBlockPlaced().getLocation();
        loc.setYaw(Math.round(p.getLocation().getYaw() / 90f) * 90f);

        final ItemStack currentItem = current;
        final String finalId = id;
        final Location finalLoc = loc;
        final Player finalPlayer = p;
        final EquipmentSlot finalSlot = slot;

        plugin.getServer().getScheduler().runTask(plugin, () -> {
            ItemStack itemInHand = finalPlayer.getInventory().getItem(finalSlot);
            if (itemInHand == null || !plugin.hasBlockId(itemInHand)) return;
            byte[] original = itemInHand.asOne().serializeAsBytes();
            if (finalPlayer.getGameMode() != GameMode.CREATIVE) itemInHand.setAmount(itemInHand.getAmount() - 1);

            // Получаем размеры мебели из конфига (если указаны)
            org.bukkit.configuration.ConfigurationSection blockSec = 
                plugin.getConfig().getConfigurationSection("blocks." + finalId);
            
            // Получаем параметры смещения и масштаба
            float offsetX = blockSec != null ? (float) blockSec.getDouble("offset_x", 0.0) : 0.0f;
            float offsetY = blockSec != null ? (float) blockSec.getDouble("offset_y", 0.0) : 0.0f;
            float offsetZ = blockSec != null ? (float) blockSec.getDouble("offset_z", 0.0) : 0.0f;
            float scale = blockSec != null ? (float) blockSec.getDouble("scale", 1.0) : 1.0f;
            
            if (blockSec != null) {
                // Проверяем специальные типы мебели
                String furnitureType = blockSec.getString("furniture_type");
                
                // Для STANDARD мебели используем NOTE_BLOCK для физики
                if ("STANDARD".equals(furnitureType) || furnitureType == null) {
                    // Стандартная обработка (1x1x1 блок с физикой)
                    Location noteBlockLoc = finalLoc.clone().add(0.5, 0, 0.5);
                    noteBlockLoc.getBlock().setType(Material.NOTE_BLOCK);

                    // Применяем смещение к ItemDisplay
                    Location displayLoc = noteBlockLoc.clone().add(0.5 + offsetX, offsetY, 0.5 + offsetZ);
                    displayLoc.setYaw(finalLoc.getYaw());
                    displayLoc.setPitch(finalLoc.getPitch());

                    ItemDisplay display = noteBlockLoc.getWorld().spawn(displayLoc, ItemDisplay.class, d -> {
                        d.setItemStack(configManager.buildItem(finalId, 1));
                        d.setTransformation(new Transformation(
                                new Vector3f(0, 0, 0),
                                new AxisAngle4f(0, 0, 0, 1),
                                new Vector3f(scale * 1.002f, scale * 1.002f, scale * 1.002f),
                                new AxisAngle4f(0, 0, 0, 1)
                        ));
                        d.getPersistentDataContainer().set(
                                new NamespacedKey(plugin, "item"), PersistentDataType.BYTE_ARRAY, original);
                        d.getPersistentDataContainer().set(
                                new NamespacedKey(plugin, "block_id"), PersistentDataType.STRING, finalId);
                    });
                    return;
                } else {
                    // Для SEAT/TABLE/CABINET используем только Interaction + ItemDisplay (без NOTE_BLOCK)
                    float width = (float) blockSec.getDouble("width", 1.0);
                    float height = (float) blockSec.getDouble("height", 1.0);
                    float depth = (float) blockSec.getDouble("depth", 1.0);
                    int facing = blockSec.getInt("facing", 0);
                    
                    furnitureManager.createFurniture(configManager.getBlock(finalId), finalLoc, 
                        new Vector3f(width, height, depth), facing, offsetX, offsetY, offsetZ, scale);
                    return;
                }
            }
            
            // Стандартная обработка (1x1x1 блок)
            Location noteBlockLoc = finalLoc.clone().add(0.5, 0, 0.5);
            noteBlockLoc.getBlock().setType(Material.NOTE_BLOCK);

            Location displayLoc = noteBlockLoc.clone().add(0.5, 0.5, 0.5);
            displayLoc.setYaw(finalLoc.getYaw());
            displayLoc.setPitch(finalLoc.getPitch());

            ItemDisplay display = noteBlockLoc.getWorld().spawn(displayLoc, ItemDisplay.class, d -> {
                d.setItemStack(configManager.buildItem(finalId, 1));
                d.setTransformation(new Transformation(
                        new Vector3f(0, 0, 0),
                        new AxisAngle4f(0, 0, 0, 1),
                        new Vector3f(1.002f, 1.002f, 1.002f),
                        new AxisAngle4f(0, 0, 0, 1)
                ));
                d.getPersistentDataContainer().set(
                        new NamespacedKey(plugin, "item"), PersistentDataType.BYTE_ARRAY, original);
                d.getPersistentDataContainer().set(
                        new NamespacedKey(plugin, "block_id"), PersistentDataType.STRING, finalId);
            });
        });
    }

    @EventHandler
    public void onBlockItemUse(PlayerInteractEvent e) {
        // ПКМ в воздухе предметом-блоком с action: MENU (например, «Тактический ящик») открывает его меню
        if (e.getHand() != EquipmentSlot.HAND || !e.getAction().isRightClick()) return;
        if (e.getClickedBlock() != null) return;

        String blockId = itemBlockId(e.getItem());
        if (blockId == null) return;

        BlockData data = configManager.getBlock(blockId);
        if (data == null || !"MENU".equals(data.action())) return;

        e.setCancelled(true);
        plugin.openItemMenu(e.getPlayer(), blockId);
    }

    /**
     * ID блока у предмета: основной ключ item_id (как хранится в buildBlockItem),
     * запасной block_id (для старых предметов).
     */
    private String itemBlockId(ItemStack item) {
        String type = configManager.getItemType(item);
        String id = configManager.getItemId(item);
        if ("BLOCK".equals(type) && id != null) return id;
        return plugin.getBlockId(item);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onBlockLeftClick(PlayerInteractEvent e) {
        if (e.getAction() != Action.LEFT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        Block block = e.getClickedBlock();
        if (block.getType() != Material.NOTE_BLOCK && block.getType() != Material.BARRIER) return;
        Location center = block.getLocation().add(0.5, 0.5, 0.5);
        for (Entity en : block.getWorld().getNearbyEntities(center, 0.85, 0.85, 0.85)) {
            if (en instanceof ItemDisplay d && d.getPersistentDataContainer().has(
                    new NamespacedKey(plugin, "block_id"), PersistentDataType.STRING)) {
                e.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onBlockInteract(PlayerInteractEvent e) {
        // Проверяем, что клик был рукой (не инструментом) и правый клик по блоку
        if (e.getHand() != EquipmentSlot.HAND || e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;

        Player p = e.getPlayer();
        Block block = e.getClickedBlock();

        // Отменяем ванильное взаимодействие только для структурных блоков (NOTE_BLOCK / BARRIER),
        // чтобы не ломать двери, сундуки и прочие обычные блоки
        if (block.getType() != Material.NOTE_BLOCK && block.getType() != Material.BARRIER) return;
        e.setCancelled(true);

        // Ищем ItemDisplay с тегом block_id в радиусе 0.85 блока от центра
        Location center = block.getLocation().add(0.5, 0.5, 0.5);
        ItemDisplay display = null;
        String blockId = null;

        for (Entity en : block.getWorld().getNearbyEntities(center, 0.85, 0.85, 0.85)) {
            if (en instanceof ItemDisplay d) {
                String id = d.getPersistentDataContainer().get(
                        new NamespacedKey(plugin, "block_id"), PersistentDataType.STRING);
                if (id != null) {
                    blockId = id;
                    display = d;
                    break;
                }
            }
        }

        if (blockId == null || display == null) return;

        BlockData data = configManager.getBlock(blockId);
        if (data == null) return;

        // Защита от двойного открытия: игрок уже смотрит в это хранилище/меню
        if (p.getOpenInventory().getTopInventory().getHolder() instanceof MilRPItems.Menu menu
                && display.equals(menu.display)) {
            e.setCancelled(true);
            return;
        }
        if (p.getOpenInventory().getTopInventory().getHolder() instanceof MilRPItems.Storage storage
                && display.equals(storage.display)) {
            e.setCancelled(true);
            return;
        }

        // Отменяем событие для структурного блока и открываем меню
        if (plugin.getConfig().getBoolean("debug", false)) {
            plugin.getLogger().info("[MilRPItems] Opening GUI for block: " + blockId);
        }
        plugin.openMenu(p, display, blockId);
    }

    /**
     * Обработка ПКМ по Interaction-сущности мебели (Paper API 26.4).
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteractionRightClick(org.bukkit.event.player.PlayerInteractEntityEvent e) {
        // Проверяем, что клик был рукой
        if (e.getHand() != EquipmentSlot.HAND) return;

        Player p = e.getPlayer();
        Entity entity = e.getRightClicked();

        // Проверяем, что это Interaction-сущность
        if (!(entity instanceof Interaction interaction)) return;

        // Проверяем, что это наша мебель
        if (!plugin.isFurniture(entity)) return;

        e.setCancelled(true);

        // Получаем ID блока
        String blockId = interaction.getPersistentDataContainer().get(
                new NamespacedKey(plugin, "block_id"), PersistentDataType.STRING);

        if (blockId == null) return;

        BlockData data = configManager.getBlock(blockId);
        if (data == null) return;

        // Открываем меню/хранилище
        plugin.openMenu(p, interaction, blockId);
    }
}
