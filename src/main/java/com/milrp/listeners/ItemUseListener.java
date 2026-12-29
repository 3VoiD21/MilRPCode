package com.milrp.listeners;

import com.milrp.MilRPItems;
import com.milrp.data.ItemData;
import com.milrp.managers.ConfigManager;
import com.milrp.mechanics.ActionExecutor;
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
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.NamespacedKey;
import org.bukkit.scheduler.BukkitTask;

public class ItemUseListener implements Listener {

    private final MilRPItems plugin;
    private final ConfigManager configManager;
    private final ActionExecutor actionExecutor;

    public ItemUseListener(MilRPItems plugin, ConfigManager configManager, ActionExecutor actionExecutor) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.actionExecutor = actionExecutor;
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (!e.getAction().isRightClick()) return;
        ItemStack item = e.getItem();
        String id = configManager.getItemId(item);
        if (id == null) return;

        ItemData data = configManager.getItemByStack(item);
        if (data == null || data.useActions() == null || data.useActions().isEmpty()) return;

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

        // Ищем первое действие с задержкой
        ItemData.Action useAction = null;
        for (ItemData.Action action : data.useActions()) {
            if (action.delay() > 0) {
                useAction = action;
                break;
            }
        }

        if (useAction == null || useAction.delay() <= 0) {
            // Немедленное действие
            processUseAction(p, item, id, data.useActions());
            return;
        }

        // Действие с задержкой
        plugin.getPending().add(p.getUniqueId());
        int slot = p.getInventory().getHeldItemSlot();
        int[] seconds = {useAction.delay()};
        plugin.getServer().getScheduler().runTaskTimer(plugin, task -> {
            ItemStack held = p.getInventory().getItemInMainHand();
            if (!p.isOnline() || p.isDead() || p.getInventory().getHeldItemSlot() != slot
                    || !id.equals(configManager.getItemId(held))) {
                p.sendActionBar(plugin.color("&cДействие прервано"));
            } else if (seconds[0] > 0) {
                p.sendActionBar(plugin.color("&eПрименение: " + seconds[0]-- + " с"));
                return;
            } else {
                processUseAction(p, held, id, data.useActions());
                p.sendActionBar(plugin.color("&aГотово"));
            }
            plugin.getPending().remove(p.getUniqueId());
            task.cancel();
        }, 0L, 20L);
    }

    private void processUseAction(Player p, ItemStack item, String id, java.util.List<ItemData.Action> actions) {
        for (ItemData.Action action : actions) {
            processSingleAction(p, action);
        }

        // Установка кулдауна
        int cooldown = actions.stream().mapToInt(ItemData.Action::cooldown).max().orElse(0);
        if (cooldown > 0) {
            plugin.getUseCooldowns().put(p.getUniqueId() + ":" + id, System.currentTimeMillis() + (long) (cooldown * 1000));
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                var component = meta.getUseCooldown();
                component.setCooldownGroup(new NamespacedKey(plugin, id));
                component.setCooldownSeconds((float) cooldown);
                meta.setUseCooldown(component);
                item.setItemMeta(meta);
            }
            p.setCooldown(item, (int) (cooldown * 20));
        }

        // Потребление предмета
        if (actions.stream().anyMatch(ItemData.Action::consume)) {
            item.setAmount(item.getAmount() - 1);
        }
    }

    private void processSingleAction(Player p, ItemData.Action action) {
        if (action == null) return;

        String type = action.type();
        String value = action.value();

        if ("sound".equals(type)) {
            actionExecutor.executeAction(p, "[sound] " + value);
        } else if ("effect".equals(type)) {
            actionExecutor.executeAction(p, "[effect] " + value);
        } else if ("launch".equals(type)) {
            actionExecutor.executeAction(p, "[launch] " + value);
        } else if ("particle".equals(type)) {
            actionExecutor.executeAction(p, "[particle] " + value);
        } else if ("message".equals(type)) {
            actionExecutor.executeAction(p, "[message] " + value);
        } else if ("console".equals(type)) {
            actionExecutor.executeAction(p, "[console] " + value);
        }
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
        if (!"WEAPON".equals(configManager.getItemType(mainHand))) return;

        com.milrp.data.GunData w = configManager.getGunByStack(mainHand);
        if (w == null) return;

        int magSize = w.magSize();
        String ammoId = w.ammoId();
        double reloadTime = w.reloadTime();

        // Если магазин полный - отменяем
        if (configManager.getMagAmmo(mainHand) >= magSize) {
            e.setCancelled(true);
            return;
        }

        // Если уже перезаряжается - отменяем
        if (plugin.getReloads().containsKey(p.getUniqueId())) {
            e.setCancelled(true);
            return;
        }

        // Проверяем достаточно ли патронов
        int needed = magSize - configManager.getMagAmmo(mainHand);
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
                if (!"WEAPON".equals(configManager.getItemType(currentMainHand)) ||
                        !configManager.getItemId(currentMainHand).equals(configManager.getItemId(mainHand))) {
                    plugin.cancelReload(p, true);
                    return;
                }

                // Если магазин полон - завершаем перезарядку
                if (configManager.getMagAmmo(currentMainHand) >= finalMagSize) {
                    plugin.cancelReload(p, true);
                    p.sendActionBar(plugin.color("&aПерезаряжено!"));
                    return;
                }

                // Отображаем таймер
                p.sendActionBar(plugin.color("&eПерезарядка: " + String.format("%.1f", finalReloadTime) + " с"));

                // По истечении времени завершаем перезарядку
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    String id = configManager.getItemId(currentMainHand);
                    com.milrp.data.GunData weaponData = configManager.getGun(id);
                    if (weaponData != null) {
                        plugin.consume(p, finalAmmoId, finalNeeded);
                        configManager.setMagAmmo(currentMainHand, finalMagSize);
                        p.playSound(p.getLocation(), weaponData.reloadSound(), 1f, 1f);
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
