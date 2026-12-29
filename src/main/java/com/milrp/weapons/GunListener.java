package com.milrp.weapons;

import com.milrp.MilRPItems;
import com.milrp.data.GunData;
import com.milrp.managers.ConfigManager;
import com.milrp.mechanics.ActionExecutor;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class GunListener implements Listener {

    private final MilRPItems plugin;
    private final ConfigManager configManager;
    private final ActionExecutor actionExecutor;

    private final Map<UUID, Long> lastShot = new HashMap<>();
    private final Map<UUID, Boolean> isFiring = new HashMap<>();

    public GunListener(MilRPItems plugin, ConfigManager configManager, ActionExecutor actionExecutor) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.actionExecutor = actionExecutor;
    }

    // ===================== SHOOT HANDLING =====================

    public void handleShoot(Player p, ItemStack item) {
        GunData data = configManager.getGunByStack(item);
        if (data == null || plugin.getReloads().containsKey(p.getUniqueId()) || p.getGameMode() == GameMode.SPECTATOR) return;

        int tick = Bukkit.getCurrentTick();
        Long last = lastShot.get(p.getUniqueId());
        if (last != null && tick - last < data.fireRate()) return;
        lastShot.put(p.getUniqueId(), (long) tick);

        int ammo = plugin.getMagAmmo(item);
        if (ammo <= 0) {
            p.playSound(p.getLocation(), data.emptySound(), 1f, 1f);
            p.sendActionBar(plugin.color("&cМагазин пуст! Нажмите F для перезарядки"));
            return;
        }

        plugin.setMagAmmo(item, ammo - 1);
        p.sendActionBar(plugin.color("&eПатроны: " + (ammo - 1) + "/" + data.magSize()));

        // Выстрел физического снаряда
        shootBullet(p, data);
    }

    private void shootBullet(Player p, GunData data) {
        Location eye = p.getEyeLocation();
        double spread = p.isSneaking() ? data.aimSpread() : data.spread();

        Random random = java.util.concurrent.ThreadLocalRandom.current();
        Vector dir = eye.getDirection()
                .add(new Vector(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).multiply(spread))
                .normalize();

        Snowball bullet = p.launchProjectile(Snowball.class);
        bullet.setGravity(false);

        // Задаём скорость напрямую (максимум ~10.0, иначе сервер срежет)
        double speed = Math.min(data.bulletSpeed(), 10.0);
        Vector velocity = dir.clone().multiply(speed);
        bullet.setVelocity(velocity);

        // Убираем торможение от воздуха и удаляем пулю на максимальной дистанции
        new org.bukkit.scheduler.BukkitRunnable() {
            double traveled = 0;
            final double step = velocity.length();

            @Override
            public void run() {
                if (!bullet.isValid() || bullet.isDead() || traveled >= data.range()) {
                    bullet.remove();
                    this.cancel();
                    return;
                }
                bullet.setVelocity(velocity);
                traveled += step;
            }
        }.runTaskTimer(plugin, 1L, 1L);

        // Сохраняем данные снаряда
        bullet.getPersistentDataContainer().set(new NamespacedKey(plugin, "is_bullet"), PersistentDataType.INTEGER, 1);
        bullet.getPersistentDataContainer().set(new NamespacedKey(plugin, "bullet_damage"), PersistentDataType.DOUBLE, data.damage());
        bullet.getPersistentDataContainer().set(new NamespacedKey(plugin, "bullet_headshot_mult"), PersistentDataType.DOUBLE, data.headshotMultiplier());

        p.getWorld().playSound(eye, data.shootSound(), 2f, 1f);

        // Визуальный след (луч)
        for (double d = 1.5; d < data.range(); d += 1.5) {
            p.getWorld().spawnParticle(Particle.CRIT, eye.clone().add(dir.clone().multiply(d)), 1, 0, 0, 0, 0);
        }

        // Отдача
        double recoil = data.recoil();
        if (recoil > 0) {
            Vector back = p.getLocation().getDirection().setY(0);
            if (back.lengthSquared() > 0.001) {
                p.setVelocity(p.getVelocity().add(back.normalize().multiply(-recoil)));
            }
            Location look = p.getLocation();
            p.setRotation(look.getYaw(), (float) Math.max(-90, look.getPitch() - recoil * 10));
        }
    }

    public void handleActivate(Player p, ItemStack item, String id, org.bukkit.configuration.ConfigurationSection use) {
        double cooldown = use.getDouble("cooldown", 1);
        plugin.getUseCooldowns().put(p.getUniqueId() + ":" + id, System.currentTimeMillis() + (long) (cooldown * 1000));

        // Выполняем действия через ActionExecutor
        if (use.contains("actions")) {
            actionExecutor.executeActions(p, use.getStringList("actions"));
        } else {
            // Backward compatibility
            for (String line : use.getStringList("effects")) {
                actionExecutor.executeAction(p, "[effect] " + line);
            }
            String sound = use.getString("sound");
            if (sound != null) actionExecutor.executeAction(p, "[sound] " + sound + " 1.0 1.0");
            String particle = use.getString("particle");
            if (particle != null) actionExecutor.executeAction(p, "[particle] " + particle + " 20");
            double launch = use.getDouble("launch", 0);
            if (launch != 0) actionExecutor.executeAction(p, "[launch] " + launch);
        }

        if (use.getBoolean("consume", false)) item.setAmount(item.getAmount() - 1);
    }

    // ===================== EVENT HANDLERS =====================

    @EventHandler
    public void onEntityInteract(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();

        // Проверяем, это ли оружие
        ItemStack gun = p.getInventory().getItemInMainHand();
        if ("WEAPON".equals(configManager.getItemType(gun))) {
            e.setCancelled(true);
            handleShoot(p, gun);
        }
    }

    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (!e.getAction().isRightClick()) return;

        Player p = e.getPlayer();
        ItemStack item = e.getItem();

        if ("WEAPON".equals(configManager.getItemType(item))) {
            e.setCancelled(true);
            handleShoot(p, item);
        }
    }

    @EventHandler
    public void onSwapHandItems(PlayerSwapHandItemsEvent e) {
        Player p = e.getPlayer();
        if (p.getGameMode() == GameMode.SPECTATOR) return;

        // Повторное нажатие F отменяет перезарядку
        if (plugin.getReloads().containsKey(p.getUniqueId())) {
            e.setCancelled(true);
            plugin.cancelReload(p, true);
            return;
        }

        ItemStack mainHand = p.getInventory().getItemInMainHand();
        if (!"WEAPON".equals(configManager.getItemType(mainHand))) return;

        GunData data = configManager.getGunByStack(mainHand);
        if (data == null) return;

        int magSize = data.magSize();
        if (plugin.getMagAmmo(mainHand) >= magSize) {
            e.setCancelled(true);
            return;
        }

        String ammoId = data.ammoId();
        String weaponId = configManager.getItemId(mainHand);
        int slot = p.getInventory().getHeldItemSlot();

        // Проверяем, есть ли патроны в инвентаре до начала перезарядки
        boolean hasAmmo = false;
        for (ItemStack item : p.getInventory().getStorageContents()) {
            if (item != null && java.util.Objects.equals(ammoId, configManager.getItemId(item))) {
                hasAmmo = true;
                break;
            }
        }
        if (!hasAmmo) {
            e.setCancelled(true);
            p.sendActionBar(plugin.color("&cНет патронов!"));
            return;
        }

        e.setCancelled(true);
        long totalTicks = Math.max(1L, Math.round(data.reloadTime() * 20.0));

        BukkitTask task = new org.bukkit.scheduler.BukkitRunnable() {
            long elapsed = 0;

            @Override
            public void run() {
                if (!p.isOnline() || p.isDead() || p.getInventory().getHeldItemSlot() != slot) {
                    plugin.cancelReload(p, true);
                    this.cancel();
                    return;
                }

                ItemStack gun = p.getInventory().getItem(slot);
                if (gun == null || !java.util.Objects.equals(weaponId, configManager.getItemId(gun))) {
                    plugin.cancelReload(p, true);
                    this.cancel();
                    return;
                }

                if (elapsed >= totalTicks) {
                    int nowAmmo = plugin.getMagAmmo(gun);
                    int needed = magSize - nowAmmo;
                    int available = 0;

                    for (ItemStack item : p.getInventory().getStorageContents()) {
                        if (item != null && java.util.Objects.equals(ammoId, configManager.getItemId(item))) {
                            available += item.getAmount();
                        }
                    }

                    int toConsume = Math.min(available, needed);
                    if (toConsume > 0) {
                        plugin.consume(p, ammoId, toConsume);
                        plugin.setMagAmmo(gun, nowAmmo + toConsume);
                        p.getInventory().setItem(slot, gun);
                        p.playSound(p.getLocation(), data.reloadSound(), 1f, 1f);
                        p.sendActionBar(plugin.color("&aПерезаряжено!"));
                    } else {
                        p.sendActionBar(plugin.color("&cНет патронов!"));
                    }

                    plugin.getReloads().remove(p.getUniqueId());
                    this.cancel();
                    return;
                }

                double left = (totalTicks - elapsed) / 20.0;
                p.sendActionBar(plugin.color("&eПерезарядка: " + String.format("%.1f", left) + " с"));
                elapsed += 2L;
            }
        }.runTaskTimer(plugin, 0L, 2L);

        plugin.getReloads().put(p.getUniqueId(), task);
    }

    @EventHandler
    public void onItemHeld(PlayerItemHeldEvent e) {
        Player p = e.getPlayer();
        if (plugin.getReloads().containsKey(p.getUniqueId())) {
            plugin.cancelReload(p, true);
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent e) {
        Player p = e.getPlayer();
        if (plugin.getReloads().containsKey(p.getUniqueId())) {
            plugin.cancelReload(p, true);
        }
    }
}
