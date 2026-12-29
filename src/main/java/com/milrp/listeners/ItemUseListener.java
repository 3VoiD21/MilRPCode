package com.milrp.listeners;

import com.milrp.MilRPItems;
import com.milrp.managers.ItemManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public class ItemUseListener implements Listener {

    private final MilRPItems plugin;
    private final ItemManager itemManager;

    public ItemUseListener(MilRPItems plugin, ItemManager itemManager) {
        this.plugin = plugin;
        this.itemManager = itemManager;
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (!e.getAction().isRightClick()) return;
        ItemStack item = e.getItem();
        String id = itemManager.getItemId(item);
        if (id == null) return;
        org.bukkit.configuration.ConfigurationSection use = plugin.getConfig()
                .getConfigurationSection("items." + id + ".use");
        if (use == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();

        String key = p.getUniqueId() + ":" + id;
        long now = System.currentTimeMillis();
        long left = plugin.getUseCooldowns().getOrDefault(key, 0L) - now;
        if (left > 0) {
            p.sendActionBar(plugin.color("&cПерезарядка: " + (left + 999) / 1000 + " с"));
            return;
        }
        if (plugin.getPending().contains(p.getUniqueId())) return;

        int delay = use.getInt("delay", 0);
        if (delay <= 0) {
            plugin.activate(p, item, id, use);
            return;
        }
        plugin.getPending().add(p.getUniqueId());
        int slot = p.getInventory().getHeldItemSlot();
        int[] seconds = {delay};
        plugin.getServer().getScheduler().runTaskTimer(plugin, task -> {
            ItemStack held = p.getInventory().getItemInMainHand();
            if (!p.isOnline() || p.isDead() || p.getInventory().getHeldItemSlot() != slot
                    || !id.equals(itemManager.getItemId(held))) {
                p.sendActionBar(plugin.color("&cДействие прервано"));
            } else if (seconds[0] > 0) {
                p.sendActionBar(plugin.color("&eПрименение: " + seconds[0]-- + " с"));
                return;
            } else {
                plugin.activate(p, held, id, use);
                p.sendActionBar(plugin.color("&aГотово"));
            }
            plugin.getPending().remove(p.getUniqueId());
            task.cancel();
        }, 0L, 20L);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrop(PlayerDropItemEvent e) {
        if (plugin.getReloads().containsKey(e.getPlayer().getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        ItemStack dropped = e.getItemDrop().getItemStack();
        plugin.setAimModel(dropped, false);
        e.getItemDrop().setItemStack(dropped);
    }
}
