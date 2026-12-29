package com.milrp.listeners;

import com.milrp.MilRPItems;
import com.milrp.managers.ItemManager;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.GameMode;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.scheduler.BukkitTask;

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

    @EventHandler
    public void onSwap(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (p.getGameMode() == GameMode.SPECTATOR) return;

        ItemStack mainHand = e.getOffHandItem();
        if (!"WEAPON".equals(itemManager.getItemType(mainHand))) return;

        org.bukkit.configuration.ConfigurationSection w = plugin.getConfig()
                .getConfigurationSection("weapons." + itemManager.getItemId(mainHand));
        if (w == null) return;

        int magSize = w.getInt("mag_size", 30);
        String ammoId = w.getString("ammo_id");
        double reloadTime = w.getDouble("reload_time", 2.5);

        // Если магазин полный - отменяем
        if (itemManager.getMagAmmo(mainHand) >= magSize) {
            e.setCancelled(true);
            return;
        }

        // Если уже перезаряжается - отменяем
        if (plugin.getReloads().containsKey(p.getUniqueId())) {
            e.setCancelled(true);
            return;
        }

        // Проверяем достаточно ли патронов
        int needed = magSize - itemManager.getMagAmmo(mainHand);
        if (!plugin.consume(p, ammoId, needed)) {
            e.setCancelled(true);
            return;
        }

        // Запускаем задачу
        int finalNeeded = needed;
        String finalAmmoId = ammoId;
        int finalMagSize = magSize;
        double finalReloadTime = reloadTime;
        int startSlot = p.getInventory().getHeldItemSlot();
        org.bukkit.scheduler.BukkitTask task = new org.bukkit.scheduler.BukkitRunnable() {
            @Override
            public void run() {
                if (!p.isOnline() || p.isDead() || p.getInventory().getHeldItemSlot() != startSlot) {
                    plugin.cancelReload(p, true);
                    return;
                }

                ItemStack currentMainHand = p.getInventory().getItemInMainHand();
                if (!"WEAPON".equals(itemManager.getItemType(currentMainHand)) || 
                        !itemManager.getItemId(currentMainHand).equals(itemManager.getItemId(mainHand))) {
                    plugin.cancelReload(p, true);
                    return;
                }

                // Если магазин полон - завершаем перезарядку
                if (itemManager.getMagAmmo(currentMainHand) >= finalMagSize) {
                    plugin.cancelReload(p, true);
                    p.sendActionBar(plugin.color("&aПерезаряжено!"));
                    return;
                }

                // Отображаем таймер
                p.sendActionBar(plugin.color("&eПерезарядка: " + String.format("%.1f", finalReloadTime) + " с"));

                // По истечении времени завершаем перезарядку
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    String id = itemManager.getItemId(currentMainHand);
                    org.bukkit.configuration.ConfigurationSection weapon = plugin.getConfig()
                            .getConfigurationSection("weapons." + id);
                    if (weapon != null) {
                        plugin.consume(p, finalAmmoId, finalNeeded);
                        itemManager.setMagAmmo(currentMainHand, finalMagSize);
                        p.playSound(p.getLocation(), weapon.getString("reload_sound", "block.iron_door.open"), 1f, 1f);
                        p.sendActionBar(plugin.color("&aПерезаряжено!"));
                    }
                });
                this.cancel();
            }
        }.runTaskTimer(plugin, 0L, (long) (finalReloadTime * 20));

        plugin.getReloads().put(p.getUniqueId(), task);
        e.setCancelled(true);
    }
}
