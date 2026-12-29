package com.milrp.listeners;

import com.milrp.MilRPItems;
import com.milrp.data.BlockData;
import com.milrp.managers.ConfigManager;
import com.milrp.MilRPItems.Storage;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Vector3f;
import org.joml.AxisAngle4f;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.entity.HumanEntity;

import java.util.ArrayList;

public class BlockListener implements Listener {

    private final MilRPItems plugin;
    private final ConfigManager configManager;

    public BlockListener(MilRPItems plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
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

    @EventHandler(ignoreCancelled = true)
    public void onEntityInteract(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        String blockId = e.getRightClicked().getPersistentDataContainer().get(
                new NamespacedKey(plugin, "block_id"), PersistentDataType.STRING);
        if (blockId != null) {
            e.setCancelled(true);
            plugin.openMenu(p, e.getRightClicked(), blockId);
            return;
        }
    }

    @EventHandler
    public void onBlockInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        Block block = e.getClickedBlock();

        if (block == null || block.getType() != Material.NOTE_BLOCK) return;

        String blockId = null;
        ItemDisplay display = null;

        Location center = block.getLocation().add(0.5, 0.5, 0.5);
        for (Entity en : block.getWorld().getNearbyEntities(center, 0.5, 0.5, 0.5)) {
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

        if (e.getAction().isRightClick()) {
            // ПКМ по блоку - отменяем звук ноты и открываем меню
            e.setCancelled(true);
            plugin.openMenu(p, display, blockId);
            return;
        }

        if (e.getAction().isLeftClick()) {
            // ЛКМ по блоку - засчитываем удары
            e.setCancelled(true);
            int hitsConfig = data.hits();
            boolean creative = p.getGameMode() == GameMode.CREATIVE;
            int needed = creative ? 1 : hitsConfig;

            String hitKey = p.getUniqueId() + ":" + block.getLocation().toString();
            int currentHits = plugin.getHits().merge(hitKey, 1, Integer::sum);

            if (currentHits >= needed) {
                plugin.getHits().remove(hitKey);
                plugin.breakFurniture(p, display, blockId);
            } else {
                p.playSound(block.getLocation(), Sound.BLOCK_WOOD_HIT, 1f, 1f);
            }
        }
    }
}
