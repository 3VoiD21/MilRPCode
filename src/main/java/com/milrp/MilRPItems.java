package com.milrp;

import com.milrp.commands.MilRPCommand;
import com.milrp.gui.MenuListener;
import com.milrp.listeners.BlockListener;
import com.milrp.listeners.ItemUseListener;
import com.milrp.managers.ItemManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.*;

public class MilRPItems extends JavaPlugin implements Listener {

    private ItemManager itemManager;
    private MilRPCommand milRPCommand;
    private BlockListener blockListener;
    private ItemUseListener itemUseListener;
    private MenuListener menuListener;

    private final Map<UUID, Integer> lastShot = new HashMap<>();
    private final Map<String, Integer> hits = new HashMap<>();
    private final Map<String, Long> useCooldowns = new HashMap<>();
    private final Set<UUID> pending = new HashSet<>();
    private final Map<UUID, Storage> openStorage = new HashMap<>();
    private final Map<UUID, BukkitTask> reloads = new HashMap<>();

    // ===================== MENU CLASSES =====================

    public static final class Menu implements InventoryHolder {
        public final String blockId;
        public Inventory inventory;
        public int page;
        public Menu(String blockId) { this.blockId = blockId; }
        @Override
        public Inventory getInventory() { return inventory; }
    }

    public static final class Storage implements InventoryHolder {
        public ItemDisplay display;
        public Inventory inventory;
        @Override
        public Inventory getInventory() { return inventory; }
    }

    // ===================== GETTERS =====================

    public Map<String, Integer> getHits() {
        return hits;
    }

    public Map<String, Long> getUseCooldowns() {
        return useCooldowns;
    }

    public Set<UUID> getPending() {
        return pending;
    }

    public Map<UUID, Storage> getOpenStorage() {
        return openStorage;
    }

    public Map<UUID, BukkitTask> getReloads() {
        return reloads;
    }

    // ===================== CORE METHODS =====================

    @Override
    public void onEnable() {
        saveDefaultConfig();

        itemManager = new ItemManager(this);
        milRPCommand = new MilRPCommand(this, itemManager);
        blockListener = new BlockListener(this, itemManager);
        itemUseListener = new ItemUseListener(this, itemManager);
        menuListener = new MenuListener(this, itemManager);

        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(blockListener, this);
        getServer().getPluginManager().registerEvents(itemUseListener, this);
        getServer().getPluginManager().registerEvents(menuListener, this);

        getServer().getScheduler().runTaskTimer(this, this::updateAim, 1L, 2L);
        Objects.requireNonNull(getCommand("milrp")).setExecutor(milRPCommand);
        Objects.requireNonNull(getCommand("milrp")).setTabCompleter(milRPCommand);
    }

    @Override
    public void onDisable() {
        reloads.values().forEach(BukkitTask::cancel);
        reloads.clear();
        for (Player pl : getServer().getOnlinePlayers()) {
            for (ItemStack it : pl.getInventory().getContents()) setAimModel(it, false);
        }
        for (Storage st : new ArrayList<>(openStorage.values())) {
            saveStorage(st);
            new ArrayList<>(st.inventory.getViewers()).forEach(HumanEntity::closeInventory);
        }
        openStorage.clear();
    }

    public Component color(String s) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(s == null ? "" : s);
    }

    public boolean hasBlockId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(new NamespacedKey(this, "block_id"), PersistentDataType.STRING);
    }

    public String getBlockId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(new NamespacedKey(this, "block_id"), PersistentDataType.STRING);
    }

    public void openCatalog(Player p, int page) {
        List<String> ids = new ArrayList<>();
        for (String section : Arrays.asList("items", "weapons", "blocks")) {
            org.bukkit.configuration.ConfigurationSection sec = getConfig().getConfigurationSection(section);
            if (sec != null) ids.addAll(sec.getKeys(false));
        }
        int pages = Math.max(1, (ids.size() + 44) / 45);
        Menu menu = new Menu(null);
        menu.page = Math.max(0, Math.min(page, pages - 1));
        Inventory inv = Bukkit.createInventory(menu, 54,
                color("&8Предметы MilRP " + (menu.page + 1) + "/" + pages));
        menu.inventory = inv;
        for (int i = 0; i < 45 && menu.page * 45 + i < ids.size(); i++) {
            inv.setItem(i, itemManager.buildItem(ids.get(menu.page * 45 + i), 1));
        }
        if (menu.page > 0) inv.setItem(45, button("&eНазад"));
        if (menu.page < pages - 1) inv.setItem(53, button("&eДальше"));
        p.openInventory(inv);
    }

    private ItemStack button(String name) {
        ItemStack item = new ItemStack(Material.ARROW);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(color(name));
        item.setItemMeta(meta);
        return item;
    }

    public void give(Player p, ItemStack item) {
        if (item == null) return;
        p.getInventory().addItem(item).values()
                .forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
    }

    public boolean consume(Player p, String id, int amount) {
        if (id == null) return false;
        ItemStack[] contents = p.getInventory().getStorageContents();
        int found = 0;
        for (ItemStack item : contents) {
            if (id.equals(itemManager.getItemId(item))) found += item.getAmount();
        }
        if (found < amount) return false;
        for (ItemStack item : contents) {
            if (amount <= 0) break;
            if (!id.equals(itemManager.getItemId(item))) continue;
            int take = Math.min(amount, item.getAmount());
            item.setAmount(item.getAmount() - take);
            amount -= take;
        }
        return true;
    }

    public void openMenu(Player p, Entity base, String blockId) {
        org.bukkit.configuration.ConfigurationSection sec = getConfig().getConfigurationSection("blocks." + blockId);
        if (sec == null) return;
        if ("STORAGE".equals(sec.getString("action"))) {
            openStorage(p, base, blockId, sec);
            return;
        }
        Menu menu = new Menu(blockId);
        Inventory inv = Bukkit.createInventory(menu, 9, color(sec.getString("name")));
        menu.inventory = inv;

        if ("MENU".equals(sec.getString("action", "MENU"))) {
            List<String> list = sec.getStringList("menu_items");
            for (int i = 0; i < Math.min(list.size(), 9); i++) {
                inv.setItem(i, itemManager.buildItem(list.get(i), 1));
            }
        } else {
            org.bukkit.configuration.ConfigurationSection crafts = sec.getConfigurationSection("crafts");
            if (crafts != null) {
                int slot = 0;
                for (String key : crafts.getKeys(false)) {
                    org.bukkit.configuration.ConfigurationSection c = crafts.getConfigurationSection(key);
                    if (c == null || slot >= 9) continue;
                    ItemStack icon = itemManager.buildItem(c.getString("result"), c.getInt("result_amount", 1));
                    if (icon == null) continue;
                    ItemMeta m = icon.getItemMeta();
                    m.lore(List.of(color("&7Требуется: &f" + c.getString("cost_item") + " x" + c.getInt("cost_amount", 1))));
                    itemManager.setCraftKey(icon, key);
                    icon.setItemMeta(m);
                    inv.setItem(slot++, icon);
                }
            }
        }
        p.openInventory(inv);
    }

    public void openStorage(Player p, Entity base, String id, org.bukkit.configuration.ConfigurationSection sec) {
        ItemDisplay display = displayOf(base, id);
        if (display == null) return;
        Storage st = openStorage.get(display.getUniqueId());
        if (st == null) {
            st = new Storage();
            st.display = display;
            int rows = Math.max(1, Math.min(6, sec.getInt("rows", 3)));
            Component title = color(sec.getString("name"));
            String glyph = sec.getString("gui_glyph", "");
            if (!glyph.isEmpty()) {
                title = Component.text()
                        .append(Component.text("\uF801" + glyph + "\uF802")
                                .font(net.kyori.adventure.key.Key.key("milrp", "gui"))
                                .color(net.kyori.adventure.text.format.NamedTextColor.WHITE))
                        .append(title).build();
            }
            st.inventory = Bukkit.createInventory(st, rows * 9, title);
            byte[] saved = display.getPersistentDataContainer().get(new NamespacedKey(this, "contents"), PersistentDataType.BYTE_ARRAY);
            if (saved != null) {
                ItemStack[] items = ItemStack.deserializeItemsFromBytes(saved);
                for (int i = 0; i < items.length; i++) {
                    if (items[i] == null || items[i].isEmpty()) continue;
                    if (i < st.inventory.getSize()) st.inventory.setItem(i, items[i]);
                    else display.getWorld().dropItemNaturally(display.getLocation(), items[i]);
                }
            }
            openStorage.put(display.getUniqueId(), st);
        }
        p.openInventory(st.inventory);
    }

    public void saveStorage(Storage st) {
        st.display.getPersistentDataContainer().set(new NamespacedKey(this, "contents"), PersistentDataType.BYTE_ARRAY,
                ItemStack.serializeItemsAsBytes(st.inventory.getContents()));
    }

    public ItemDisplay displayOf(Entity base, String id) {
        for (Entity en : base.getNearbyEntities(0.3, 1, 0.3)) {
            if (en instanceof ItemDisplay d && id.equals(d.getPersistentDataContainer()
                    .get(new NamespacedKey(this, "block_id"), PersistentDataType.STRING))) return d;
        }
        return null;
    }

    public void breakFurniture(Player p, Interaction base, String id) {
        ItemDisplay display = displayOf(base, id);
        if (display == null) return;

        Location loc = display.getLocation().getBlock().getLocation();
        var check = new org.bukkit.event.block.BlockBreakEvent(display.getLocation().getBlock(), p);
        check.setDropItems(false);
        if (!check.callEvent() || !display.isValid()) return;

        Location drop = loc.clone().add(0.5, 0.3, 0.5);
        ItemStack item = itemManager.buildItem(id, 1);

        Storage st = openStorage.remove(display.getUniqueId());
        if (st != null) {
            saveStorage(st);
            new ArrayList<>(st.inventory.getViewers()).forEach(HumanEntity::closeInventory);
        }

        var pdc = display.getPersistentDataContainer();
        byte[] contents = pdc.get(new NamespacedKey(this, "contents"), PersistentDataType.BYTE_ARRAY);
        if (contents != null) {
            for (ItemStack content : ItemStack.deserializeItemsFromBytes(contents)) {
                if (content != null && !content.isEmpty()) drop.getWorld().dropItemNaturally(drop, content);
            }
        }

        byte[] original = pdc.get(new NamespacedKey(this, "item"), PersistentDataType.BYTE_ARRAY);
        if (original != null) item = ItemStack.deserializeBytes(original);

        display.remove();
        display.getLocation().getBlock().setType(Material.AIR);

        if (p.getGameMode() != GameMode.CREATIVE && item != null) drop.getWorld().dropItemNaturally(drop, item);
        drop.getWorld().playSound(drop, Sound.BLOCK_WOOD_BREAK, 1f, 1f);
    }

    // ===================== WEAPON METHODS =====================

    private org.bukkit.configuration.ConfigurationSection weapon(ItemStack item) {
        if (!"WEAPON".equals(itemManager.getItemType(item))) return null;
        return getConfig().getConfigurationSection("weapons." + itemManager.getItemId(item));
    }

    private int magazine(ItemStack item) {
        return item.getItemMeta().getPersistentDataContainer()
                .getOrDefault(new NamespacedKey(this, "mag_ammo"), PersistentDataType.INTEGER, 0);
    }

    private void setMagazine(ItemStack item, int value) {
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(new NamespacedKey(this, "mag_ammo"), PersistentDataType.INTEGER, value);
        item.setItemMeta(meta);
    }

    public void shoot(Player p, ItemStack item) {
        org.bukkit.configuration.ConfigurationSection w = weapon(item);
        if (w == null || reloads.containsKey(p.getUniqueId()) || p.getGameMode() == GameMode.SPECTATOR) return;
        int tick = Bukkit.getCurrentTick();
        Integer last = lastShot.get(p.getUniqueId());
        if (last != null && tick - last < w.getInt("fire_rate", 3)) return;
        lastShot.put(p.getUniqueId(), tick);

        int ammo = magazine(item);
        if (ammo <= 0) {
            p.playSound(p.getLocation(), w.getString("empty_sound", "block.lever.click"), 1f, 1f);
            p.sendActionBar(color("&cМагазин пуст! Нажмите F для перезарядки"));
            return;
        }
        setMagazine(item, ammo - 1);
        p.sendActionBar(color("&eПатроны: " + (ammo - 1) + "/" + w.getInt("mag_size", 30)));

        Location eye = p.getEyeLocation();
        double spread = w.getDouble(p.isSneaking() ? "aim_spread" : "spread", 0.02);
        Random random = java.util.concurrent.ThreadLocalRandom.current();
        Vector dir = eye.getDirection().add(new Vector(random.nextGaussian(), random.nextGaussian(),
                random.nextGaussian()).multiply(spread)).normalize();
        double range = w.getDouble("range", 80);
        p.getWorld().playSound(eye, w.getString("shoot_sound", "entity.firework_rocket.blast"), 2f, 1f);

        RayTraceResult hit = p.getWorld().rayTrace(eye, dir, range, FluidCollisionMode.NEVER, true, 0.1,
                en -> en instanceof LivingEntity && !en.equals(p)
                        && !(en instanceof Player other && other.getGameMode() == GameMode.SPECTATOR));
        double distance = hit == null ? range : hit.getHitPosition().distance(eye.toVector());
        for (double d = 1.5; d < distance; d += 1.5) {
            p.getWorld().spawnParticle(Particle.CRIT, eye.clone().add(dir.clone().multiply(d)), 1, 0, 0, 0, 0);
        }
        if (hit != null && hit.getHitEntity() instanceof LivingEntity target) {
            double damage = w.getDouble("damage", 6.5);
            if (hit.getHitPosition().getY() >= target.getEyeLocation().getY() - 0.25) {
                damage *= w.getDouble("headshot_multiplier", 1.8);
                p.playSound(p.getLocation(), "entity.player.attack.crit", 1f, 1f);
            }
            target.setNoDamageTicks(0);
            target.damage(damage, p);
        }

        double recoil = w.getDouble("recoil", 0.15);
        if (recoil > 0) {
            Vector back = p.getLocation().getDirection().setY(0);
            if (back.lengthSquared() > 0.001) {
                p.setVelocity(p.getVelocity().add(back.normalize().multiply(-recoil)));
            }
            Location look = p.getLocation();
            p.setRotation(look.getYaw(), (float) Math.max(-90, look.getPitch() - recoil * 10));
        }
    }

    public void activate(Player p, ItemStack item, String id, org.bukkit.configuration.ConfigurationSection use) {
        double cooldown = use.getDouble("cooldown", 1);
        useCooldowns.put(p.getUniqueId() + ":" + id, System.currentTimeMillis() + (long) (cooldown * 1000));
        if (cooldown > 0) {
            ItemMeta meta = item.getItemMeta();
            var component = meta.getUseCooldown();
            component.setCooldownGroup(new NamespacedKey(this, id));
            component.setCooldownSeconds((float) cooldown);
            meta.setUseCooldown(component);
            item.setItemMeta(meta);
            p.setCooldown(item, (int) (cooldown * 20));
        }

        for (String line : use.getStringList("effects")) {
            try {
                String[] part = line.split(":");
                var effect = io.papermc.paper.registry.RegistryAccess.registryAccess()
                        .getRegistry(io.papermc.paper.registry.RegistryKey.MOB_EFFECT)
                        .get(NamespacedKey.minecraft(part[0]));
                if (effect == null) throw new IllegalArgumentException();
                p.addPotionEffect(new PotionEffect(effect,
                        Integer.parseInt(part[1]) * 20, Integer.parseInt(part[2]) - 1));
            } catch (RuntimeException ex) {
                getLogger().warning("Неверный эффект у " + id + ": " + line);
            }
        }
        String sound = use.getString("sound");
        if (sound != null) p.getWorld().playSound(p.getLocation(), sound, 1f, 1f);
        String particle = use.getString("particle");
        if (particle != null) {
            try {
                p.getWorld().spawnParticle(Particle.valueOf(particle), p.getLocation().add(0, 1, 0), 20, 0.4, 0.5, 0.4);
            } catch (IllegalArgumentException ex) {
                getLogger().warning("Неверная частица у " + id + ": " + particle);
            }
        }
        double launch = use.getDouble("launch", 0);
        if (launch != 0) p.setVelocity(p.getLocation().getDirection().multiply(launch));
        if (use.getBoolean("consume", false)) item.setAmount(item.getAmount() - 1);
    }

    public void cancelReload(Player p, boolean notify) {
        BukkitTask task = reloads.remove(p.getUniqueId());
        if (task == null) return;
        task.cancel();
        if (notify) p.sendActionBar(color("&cПерезарядка отменена"));
    }

    private int count(Player p, String id) {
        int found = 0;
        for (ItemStack item : p.getInventory().getStorageContents()) {
            if (id.equals(itemManager.getItemId(item))) found += item.getAmount();
        }
        return found;
    }

    // ===================== AIM/UPDATE =====================

    private void updateAim() {
        for (Player p : getServer().getOnlinePlayers()) {
            int heldSlot = p.getInventory().getHeldItemSlot();
            for (int i = 0; i < p.getInventory().getSize(); i++) {
                ItemStack item = p.getInventory().getItem(i);
                org.bukkit.configuration.ConfigurationSection w = weapon(item);
                if (w == null) continue;
                boolean aiming = i == heldSlot && p.isSneaking() && !reloads.containsKey(p.getUniqueId());
                setAimModel(item, aiming);
                int zoom = w.getInt("zoom_level", 2);
                if (aiming && zoom > 0) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 10, zoom - 1, false, false, false));
                }
            }
        }
    }

    public void setAimModel(ItemStack item, boolean aiming) {
        org.bukkit.configuration.ConfigurationSection w = weapon(item);
        if (w == null) return;
        String name = w.getString("model");
        if (aiming) name = w.getString("aim_model", name);
        if (name == null) return;
        NamespacedKey model = NamespacedKey.fromString(name);
        ItemMeta meta = item.getItemMeta();
        if (model == null || model.equals(meta.getItemModel())) return;
        meta.setItemModel(model);
        item.setItemMeta(meta);
    }

    // ===================== EVENT HANDLERS =====================

    @EventHandler
    public void onBookEdit(PlayerEditBookEvent e) {
        BookMeta old = e.getPreviousBookMeta();
        String id = old.getPersistentDataContainer().get(new NamespacedKey(this, "item_id"), PersistentDataType.STRING);
        if (id == null) return;
        BookMeta updated = e.getNewBookMeta();
        updated.displayName(old.displayName());
        updated.setItemModel(old.getItemModel());
        updated.getPersistentDataContainer().set(new NamespacedKey(this, "item_id"), PersistentDataType.STRING, id);
        updated.getPersistentDataContainer().set(new NamespacedKey(this, "item_type"), PersistentDataType.STRING, "BOOK");
        e.setNewBookMeta(updated);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        cancelReload(e.getPlayer(), false);
        lastShot.remove(e.getPlayer().getUniqueId());
        for (ItemStack it : e.getPlayer().getInventory().getContents()) setAimModel(it, false);
        String prefix = e.getPlayer().getUniqueId() + ":";
        hits.keySet().removeIf(k -> k.startsWith(prefix));
        long now = System.currentTimeMillis();
        useCooldowns.values().removeIf(end -> end <= now);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onReloadDrop(PlayerDropItemEvent e) {
        if (reloads.containsKey(e.getPlayer().getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        ItemStack dropped = e.getItemDrop().getItemStack();
        setAimModel(dropped, false);
        e.getItemDrop().setItemStack(dropped);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onReloadClick(InventoryClickEvent e) {
        if (reloads.containsKey(e.getWhoClicked().getUniqueId())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onReloadDrag(InventoryDragEvent e) {
        if (reloads.containsKey(e.getWhoClicked().getUniqueId())) e.setCancelled(true);
    }

    @EventHandler
    public void onGunnerDeath(PlayerDeathEvent e) {
        cancelReload(e.getPlayer(), false);
        e.getDrops().forEach(it -> setAimModel(it, false));
        for (ItemStack it : e.getPlayer().getInventory().getContents()) setAimModel(it, false);
    }
}
