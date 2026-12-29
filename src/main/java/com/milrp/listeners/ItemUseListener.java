package com.milrp.listeners;

import com.milrp.MilRPItems;
import com.milrp.data.ItemData;
import com.milrp.data.MeleeData;
import com.milrp.managers.ConfigManager;
import com.milrp.mechanics.ActionExecutor;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

public class ItemUseListener implements Listener {

    private final MilRPItems plugin;
    private final ConfigManager configManager;
    private final ActionExecutor actionExecutor;

    public ItemUseListener(MilRPItems plugin, ConfigManager configManager, ActionExecutor actionExecutor) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.actionExecutor = actionExecutor;
    }

    // ===================== MELEE =====================

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onMeleeHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p)) return;
        if (e.getDamager().getUniqueId().equals(e.getEntity().getUniqueId())) return;

        ItemStack weapon = p.getInventory().getItemInMainHand();
        MeleeData data = configManager.getMeleeByStack(weapon);
        if (data == null) return;

        // Кулдаун атаки (соответствует attack_speed)
        double attacksPerSecond = data.attackSpeed();
        if (attacksPerSecond > 0) {
            String key = p.getUniqueId() + ":" + data.id() + ":attack";
            long now = System.currentTimeMillis();
            long next = plugin.getUseCooldowns().getOrDefault(key, 0L);
            if (now < next) {
                e.setCancelled(true);
                return;
            }
            plugin.getUseCooldowns().put(key, now + (long) (1000.0 / attacksPerSecond));
        }

        e.setDamage(data.damage());

        if (data.launchStrength() > 0 && e.getEntity() instanceof LivingEntity target) {
            Vector dir = target.getLocation().toVector().subtract(p.getLocation().toVector()).setY(0);
            if (dir.lengthSquared() > 0.001) {
                dir.normalize().multiply(data.launchStrength()).setY(0.35);
                target.setVelocity(target.getVelocity().add(dir));
            }
        }

        if (data.sound() != null) actionExecutor.executeAction(p, "[sound] " + data.sound() + " 1.0 1.0");
        if (data.particle() != null) actionExecutor.executeAction(p, "[particle] " + data.particle() + " 15");
        if (data.effects() != null) {
            for (String effect : data.effects()) {
                actionExecutor.executeAction(p, "[effect] " + effect);
            }
        }
        if (data.onHitActions() != null && !data.onHitActions().isEmpty()) {
            actionExecutor.executeActions(p, data.onHitActions());
        }
    }

    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (!e.getAction().isRightClick()) return;
        ItemStack item = e.getItem();
        if (item == null) return;

        // Спецспособности холодного оружия по ПКМ
        MeleeData melee = configManager.getMeleeByStack(item);
        if (melee != null) {
            if (melee.onHitActions() == null || melee.onHitActions().isEmpty()) return;
            e.setCancelled(true);
            handleMeleeUse(e.getPlayer(), melee);
            return;
        }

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

    /**
     * ПКМ холодным оружием: ближний бой без патронов/снарядов, только use-действия.
     */
    private void handleMeleeUse(Player p, MeleeData data) {
        String key = p.getUniqueId() + ":" + data.id();
        long now = System.currentTimeMillis();
        long left = plugin.getUseCooldowns().getOrDefault(key, 0L) - now;
        if (left > 0) {
            p.sendActionBar(plugin.color("&cПерезарядка: " + (left + 999) / 1000 + " с"));
            return;
        }
        actionExecutor.executeActions(p, data.onHitActions());
        if (data.cooldownSeconds() > 0) {
            plugin.getUseCooldowns().put(key, now + data.cooldownSeconds() * 1000L);
        }
    }

    private void processUseAction(Player p, ItemStack item, String id, java.util.List<ItemData.Action> actions) {
        for (ItemData.Action action : actions) {
            processSingleAction(p, action);
        }

        // Установка кулдауна
        int cooldown = actions.stream().mapToInt(ItemData.Action::cooldown).max().orElse(0);
        if (cooldown > 0) {
            plugin.getUseCooldowns().put(p.getUniqueId() + ":" + id, System.currentTimeMillis() + (long) (cooldown * 1000));
            p.setCooldown(item.getType(), cooldown * 20);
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

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrop(PlayerDropItemEvent e) {
        Player p = e.getPlayer();
        if (plugin.getReloads().containsKey(p.getUniqueId())) {
            // Во время перезарядки запрещаем выброс только перезаряжаемого оружия
            if (configManager.getGunByStack(e.getItemDrop().getItemStack()) != null) {
                e.setCancelled(true);
                return;
            }
        }
        ItemStack dropped = e.getItemDrop().getItemStack();
        plugin.setAimModel(dropped, false);
        e.getItemDrop().setItemStack(dropped);
    }
}
