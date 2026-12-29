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
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public class GunListener implements Listener {

    private final MilRPItems plugin;
    private final ConfigManager configManager;
    private final ActionExecutor actionExecutor;

    private final Map<UUID, Long> lastShot = new HashMap<>();

    // Данные динамических пуль (сущность ItemDisplay -> параметры)
    private static final class Bullet {
        final Player shooter;
        final GunData gun;
        final Vector velocity;
        double traveled;

        Bullet(Player shooter, GunData gun, Vector velocity) {
            this.shooter = shooter;
            this.gun = gun;
            this.velocity = velocity;
        }
    }

    private final Map<UUID, Bullet> bullets = new HashMap<>();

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

        shootBullet(p, data);
    }

    private void shootBullet(Player p, GunData data) {
        Location eye = p.getEyeLocation();
        double spread = p.isSneaking() ? data.aimSpread() : data.spread();
        java.util.Random random = java.util.concurrent.ThreadLocalRandom.current();
        Vector dir = eye.getDirection()
                .add(new Vector(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).multiply(spread))
                .normalize();

        double speed = Math.max(0.05, data.bulletSpeed());
        Vector step = dir.clone().multiply(speed / 20.0); // скорость в блоках за тик

        // Визуальная пуля: ItemDisplay с моделью bullet_model
        ItemDisplay display = p.getWorld().spawn(eye.clone().add(dir.clone().multiply(0.8)), ItemDisplay.class, d -> {
            ItemStack visual = new ItemStack(Material.PAPER);
            ItemMeta meta = visual.getItemMeta();
            if (data.bulletModel() != null) {
                NamespacedKey key = NamespacedKey.fromString(data.bulletModel().asString());
                if (key != null) meta.setItemModel(key);
            }
            visual.setItemMeta(meta);
            d.setItemStack(visual);
            d.setBillboard(Display.Billboard.CENTER);
            d.getPersistentDataContainer().set(new NamespacedKey(plugin, "is_bullet"), PersistentDataType.INTEGER, 1);
        });

        bullets.put(display.getUniqueId(), new Bullet(p, data, step));

        p.getWorld().playSound(eye, data.shootSound(), 2f, 1f);

        // Отдача
        double recoil = data.recoil();
        if (recoil > 0) {
            Vector back = p.getLocation().getDirection().setY(0);
            if (back.lengthSquared() > 0.001) {
                p.setVelocity(p.getVelocity().add(back.normalize().multiply(-recoil * 0.3)));
            }
            Location look = p.getLocation();
            p.setRotation(look.getYaw(), (float) Math.max(-90, look.getPitch() - recoil * 10));
        }

        startBulletTask();
    }

    private BukkitTask bulletTask;

    private void startBulletTask() {
        if (bulletTask != null) return;
        bulletTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tickBullets, 1L, 1L);
    }

    private void tickBullets() {
        if (bullets.isEmpty()) {
            if (bulletTask != null) {
                bulletTask.cancel();
                bulletTask = null;
            }
            return;
        }
        java.util.Iterator<Map.Entry<UUID, Bullet>> it = bullets.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Bullet> entry = it.next();
            Entity entity = Bukkit.getEntity(entry.getKey());
            if (!(entity instanceof ItemDisplay display) || !display.isValid()) {
                it.remove();
                continue;
            }

            Bullet b = entry.getValue();
            World world = display.getWorld();

            // Гравитация (если включена)
            if (b.gun.gravity()) {
                b.velocity.add(new Vector(0, -0.04, 0));
            }

            Location from = display.getLocation();
            Location to = from.clone().add(b.velocity);
            double stepLen = b.velocity.length();

            // Проверка попадания по пути
            RayTraceResult blockHit = world.rayTraceBlocks(from, b.velocity.clone().normalize(), stepLen + 0.1);
            LivingEntity target = findTarget(world, from, to, b.shooter);
            boolean hitEntity = target != null;
            boolean hitBlock = blockHit != null && (target == null || blockHit.getHitPosition().distanceSquared(from.toVector())
                    <= target.getLocation().add(0, target.getHeight() / 2.0, 0).toVector().distanceSquared(from.toVector()));

            if (hitEntity || hitBlock) {
                Location impact;
                if (hitEntity) {
                    impact = closestPoint(from, to, target.getEyeLocation());
                    applyHit(b, target, impact);
                } else {
                    impact = blockHit.getHitPosition().toLocation(world);
                    applyBlockHit(b, display, impact, blockHit);
                }
                playHitActions(b, display, impact);
                b.shooter.sendActionBar(plugin.color("&7Последний выстрел &8— &f" + (int) b.gun.damage()
                        + " урона &8| &7дистанция &f" + String.format("%.1f", b.traveled) + " м"));
                display.remove();
                it.remove();
                continue;
            }

            b.traveled += stepLen;
            if (b.traveled >= b.gun.range()) {
                display.remove();
                it.remove();
                continue;
            }

            display.teleport(to);
        }
    }

    private LivingEntity findTarget(World world, Location from, Location to, Player shooter) {
        BoundingBox box = new BoundingBox(
                Math.min(from.getX(), to.getX()) - 0.4, Math.min(from.getY(), to.getY()) - 0.4, Math.min(from.getZ(), to.getZ()) - 0.4,
                Math.max(from.getX(), to.getX()) + 0.4, Math.max(from.getY(), to.getY()) + 0.4, Math.max(from.getZ(), to.getZ()) + 0.4);
        LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity en : world.getNearbyEntities(box, e -> e instanceof LivingEntity && !e.isDead()
                && !(e instanceof ArmorStand)
                && !e.getUniqueId().equals(shooter.getUniqueId()))) {
            if (!(en instanceof LivingEntity le)) continue;
            double d = en.getLocation().add(0, en.getHeight() / 2.0, 0).distanceSquared(from);
            if (d < bestDist) {
                bestDist = d;
                best = le;
            }
        }
        return best;
    }

    private Location closestPoint(Location from, Location to, Location point) {
        Vector a = from.toVector();
        Vector ab = to.toVector().subtract(a);
        double lenSq = ab.lengthSquared();
        if (lenSq < 1e-6) return from.clone();
        double t = point.toVector().subtract(a).dot(ab) / lenSq;
        t = Math.max(0.0, Math.min(1.0, t));
        return a.clone().add(ab.multiply(t)).toLocation(from.getWorld());
    }

    private void applyHit(Bullet b, LivingEntity target, Location impact) {
        double damage = b.gun.damage();
        // Хедшот: точка попадания у головы цели
        double eyeY = target.getEyeLocation().getY();
        double hitY = impact.getY();
        if (hitY >= eyeY - 0.3) {
            damage *= b.gun.headshotMultiplier();
        }
        target.setNoDamageTicks(0);
        target.damage(damage, b.shooter);
    }

    private void applyBlockHit(Bullet b, ItemDisplay display, Location impact, RayTraceResult hit) {
        // Искры о блок
        if (hit.getHitBlockFace() != null) {
            b.shooter.getWorld().spawnParticle(Particle.CRIT, impact, 6, 0.1, 0.1, 0.1, 0.05);
        }
    }

    private void playHitActions(Bullet b, ItemDisplay display, Location impact) {
        if (b.gun.onHitActions() == null || b.gun.onHitActions().isEmpty()) return;
        if (b.shooter != null && b.shooter.isOnline()) {
            actionExecutor.executeActionsAt(b.shooter, impact, b.gun.onHitActions());
        }
    }

    public void clearPlayer(UUID uuid) {
        lastShot.remove(uuid);
    }

    public void clearBullets() {
        if (bulletTask != null) {
            bulletTask.cancel();
            bulletTask = null;
        }
        for (UUID id : bullets.keySet()) {
            Entity e = Bukkit.getEntity(id);
            if (e != null) e.remove();
        }
        bullets.clear();
    }

    // ===================== EVENT HANDLERS =====================

    @EventHandler
    public void onEntityInteract(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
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

        // Пока идёт перезарядка, F не свапает руки (повторное нажатие отменяет перезарядку)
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
            if (item != null && Objects.equals(ammoId, configManager.getItemId(item))) {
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
                boolean done = false;
                try {
                    if (!p.isOnline() || p.isDead() || p.getInventory().getHeldItemSlot() != slot) {
                        plugin.cancelReload(p, true);
                        return;
                    }

                    ItemStack gun = p.getInventory().getItem(slot);
                    if (gun == null || !Objects.equals(weaponId, configManager.getItemId(gun))) {
                        plugin.cancelReload(p, true);
                        return;
                    }

                    if (elapsed >= totalTicks) {
                        int nowAmmo = plugin.getMagAmmo(gun);
                        int needed = magSize - nowAmmo;
                        int available = 0;

                        for (ItemStack item : p.getInventory().getStorageContents()) {
                            if (item != null && Objects.equals(ammoId, configManager.getItemId(item))) {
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
                        done = true;
                        return;
                    }

                    double left = (totalTicks - elapsed) / 20.0;
                    p.sendActionBar(plugin.color("&eПерезарядка: " + String.format("%.1f", left) + " с"));
                    elapsed += 2L;
                } finally {
                    if (done || !p.isOnline() || p.isDead()) {
                        plugin.getReloads().remove(p.getUniqueId());
                        this.cancel();
                    }
                }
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

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrop(PlayerDropItemEvent e) {
        Player p = e.getPlayer();
        UUID uuid = p.getUniqueId();
        if (!plugin.getReloads().containsKey(uuid)) return;
        // Блокируем выброс только перезаряжаемого оружия в текущем слоте
        ItemStack dropped = e.getItemDrop().getItemStack();
        GunData gun = configManager.getGunByStack(dropped);
        if (gun == null) return;
        e.setCancelled(true);
        plugin.cancelReload(p, true);
    }
}
