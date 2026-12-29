package com.milrp.listeners;

import com.milrp.MilRPItems;
import com.milrp.managers.ItemManager;
import org.bukkit.*;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class BlockListener implements Listener {

    private final MilRPItems plugin;
    private final ItemManager itemManager;

    public BlockListener(MilRPItems plugin, ItemManager itemManager) {
        this.plugin = plugin;
        this.itemManager = itemManager;
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        ItemStack hand = e.getItemInHand();
        if (!"BLOCK".equals(itemManager.getItemType(hand)) || 
            !plugin.hasBlockId(hand)) return;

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
        
        Location loc = e.getBlockPlaced().getLocation().add(0.5, 0, 0.5);
        loc.setYaw(Math.round(p.getLocation().getYaw() / 90f) * 90f);

        plugin.getServer().getScheduler().runTask(plugin, () -> {
            ItemStack current = p.getInventory().getItem(slot);
            if (!plugin.hasBlockId(current)) return;
            byte[] original = current.asOne().serializeAsBytes();
            if (p.getGameMode() != GameMode.CREATIVE) current.setAmount(current.getAmount() - 1);

            loc.getWorld().spawn(loc.clone().add(0, 0.5, 0), ItemDisplay.class, d -> {
                d.setItemStack(itemManager.buildItem(plugin.getBlockId(current), 1));
                d.getPersistentDataContainer().set(
                        new NamespacedKey(plugin, "item"), PersistentDataType.BYTE_ARRAY, original);
                d.getPersistentDataContainer().set(
                        new NamespacedKey(plugin, "block_id"), PersistentDataType.STRING, plugin.getBlockId(current));
            });
            loc.getWorld().spawn(loc, Interaction.class, i -> {
                i.setInteractionWidth(1.0f);
                i.setInteractionHeight(1.0f);
                i.getPersistentDataContainer().set(
                        new NamespacedKey(plugin, "block_id"), PersistentDataType.STRING, plugin.getBlockId(current));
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
        ItemStack gun = p.getInventory().getItemInMainHand();
        if ("WEAPON".equals(itemManager.getItemType(gun))) {
            e.setCancelled(true);
            plugin.shoot(p, gun);
        }
    }

    @EventHandler
    public void onPunch(PrePlayerAttackEntityEvent e) {
        if (!(e.getAttacked() instanceof Interaction base)) return;
        String id = base.getPersistentDataContainer().get(
                new NamespacedKey(plugin, "block_id"), PersistentDataType.STRING);
        if (id == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (p.getGameMode() == GameMode.ADVENTURE || p.getGameMode() == GameMode.SPECTATOR) return;

        String hitKey = p.getUniqueId() + ":" + base.getUniqueId();
        int count = plugin.getHits().merge(hitKey, 1, Integer::sum);
        if (count == 1) plugin.getServer().getScheduler().runTaskLater(plugin, 
                () -> plugin.getHits().remove(hitKey), 60L);
        boolean creative = p.getGameMode() == GameMode.CREATIVE;
        if (!creative && count < plugin.getConfig().getInt("blocks." + id + ".hits", 3)) {
            p.playSound(base.getLocation(), Sound.BLOCK_WOOD_HIT, 1f, 1f);
            return;
        }
        plugin.getHits().remove(hitKey);
        plugin.breakFurniture(p, base, id);
    }

    private void breakFurniture(Player p, Interaction base, String id) {
        var check = new org.bukkit.event.block.BlockBreakEvent(base.getLocation().getBlock(), p);
        check.setDropItems(false);
        if (!check.callEvent() || !base.isValid()) return;

        Location drop = base.getLocation().add(0, 0.3, 0);
        ItemStack item = itemManager.buildItem(id, 1);
        ItemDisplay display = displayOf(base, id);
        if (display != null) {
            MilRPItems.Storage st = plugin.getOpenStorage().remove(display.getUniqueId());
            if (st != null) {
                plugin.saveStorage(st);
                new ArrayList<>(st.inventory.getViewers()).forEach(org.bukkit.entity.HumanEntity::closeInventory);
            }
            var pdc = display.getPersistentDataContainer();
            byte[] contents = pdc.get(new NamespacedKey(plugin, "contents"), PersistentDataType.BYTE_ARRAY);
            if (contents != null) {
                for (ItemStack content : ItemStack.deserializeItemsFromBytes(contents)) {
                    if (content != null && !content.isEmpty()) drop.getWorld().dropItemNaturally(drop, content);
                }
            }
            byte[] original = pdc.get(new NamespacedKey(plugin, "item"), PersistentDataType.BYTE_ARRAY);
            if (original != null) item = ItemStack.deserializeBytes(original);
            display.remove();
        }
        base.remove();
        if (p.getGameMode() != GameMode.CREATIVE && item != null) {
            drop.getWorld().dropItemNaturally(drop, item);
        }
        drop.getWorld().playSound(drop, Sound.BLOCK_WOOD_BREAK, 1f, 1f);
    }

    private ItemDisplay displayOf(Entity base, String id) {
        for (Entity en : base.getNearbyEntities(0.3, 1, 0.3)) {
            if (en instanceof ItemDisplay d && id.equals(d.getPersistentDataContainer()
                    .get(new NamespacedKey(plugin, "block_id"), PersistentDataType.STRING))) return d;
        }
        return null;
    }
}
