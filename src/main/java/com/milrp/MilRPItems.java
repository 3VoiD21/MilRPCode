package com.milrp;

import com.milrp.commands.MilRPCommand;
import com.milrp.gui.MenuListener;
import com.milrp.listeners.BlockListener;
import com.milrp.listeners.ItemUseListener;
import com.milrp.managers.ConfigManager;
import com.milrp.mechanics.ActionExecutor;
import com.milrp.weapons.GunListener;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.*;

public class MilRPItems extends JavaPlugin implements Listener {

    private ConfigManager configManager;
    private ActionExecutor actionExecutor;
    private MilRPCommand milRPCommand;
    private BlockListener blockListener;
    private ItemUseListener itemUseListener;
    private MenuListener menuListener;
    private GunListener gunListener;

    private final Map<UUID, Integer> lastShot = new HashMap<>();
    private final Map<String, Integer> hits = new HashMap<>();
    private final Map<String, Long> useCooldowns = new HashMap<>();
    private final Set<UUID> pending = new HashSet<>();
    private final Map<UUID, Storage> openStorage = new HashMap<>();
    private final Map<UUID, BukkitTask> reloads = new HashMap<>();

    // ===================== MENU CLASSES =====================

    public static final class Menu implements InventoryHolder {
        public final String blockId;
        public final ItemDisplay display;
        public final String pickupBlockId;
        public Inventory inventory;
        public int page;
        public Menu(String blockId, ItemDisplay display, String pickupBlockId) {
            this.blockId = blockId;
            this.display = display;
            this.pickupBlockId = pickupBlockId;
        }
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

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public int getMagAmmo(ItemStack item) {
        return configManager.getMagAmmo(item);
    }

    public void setMagAmmo(ItemStack item, int value) {
        configManager.setMagAmmo(item, value);
    }

    public void setCraftKey(ItemStack item, String value) {
        configManager.setCraftKey(item, value);
    }

    public String getCraftKey(ItemStack item) {
        return configManager.getCraftKey(item);
    }

    public ActionExecutor getActionExecutor() {
        return actionExecutor;
    }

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

        configManager = new ConfigManager(this);
        actionExecutor = new ActionExecutor(this);
        milRPCommand = new MilRPCommand(this, configManager);
        blockListener = new BlockListener(this, configManager);
        itemUseListener = new ItemUseListener(this, configManager, actionExecutor);
        menuListener = new MenuListener(this, configManager);
        gunListener = new GunListener(this, configManager, actionExecutor);

        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(blockListener, this);
        getServer().getPluginManager().registerEvents(itemUseListener, this);
        getServer().getPluginManager().registerEvents(menuListener, this);
        getServer().getPluginManager().registerEvents(gunListener, this);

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

    // ===================== WEAPON MECHANICS =====================

    public void cancelReload(Player p, boolean notify) {
        BukkitTask task = reloads.remove(p.getUniqueId());
        if (task == null) return;
        task.cancel();
        if (notify) p.sendActionBar(color("&cПерезарядка отменена"));
    }

    private int count(Player p, String id) {
        int found = 0;
        for (ItemStack item : p.getInventory().getStorageContents()) {
            if (id.equals(configManager.getItemId(item))) found += item.getAmount();
        }
        return found;
    }

    // ===================== AIM/UPDATE =====================

    private void updateAim() {
        for (Player p : getServer().getOnlinePlayers()) {
            int heldSlot = p.getInventory().getHeldItemSlot();
            for (int i = 0; i < p.getInventory().getSize(); i++) {
                ItemStack item = p.getInventory().getItem(i);
                org.bukkit.configuration.ConfigurationSection w = getConfig().getConfigurationSection("weapons." + configManager.getItemId(item));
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
        org.bukkit.configuration.ConfigurationSection w = getConfig().getConfigurationSection("weapons." + configManager.getItemId(item));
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

    // ===================== BLOCK/DATA METHODS =====================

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
        Menu menu = new Menu(null, null, null);
        menu.page = Math.max(0, Math.min(page, pages - 1));
        Inventory inv = Bukkit.createInventory(menu, 54,
                color("&8Предметы MilRP " + (menu.page + 1) + "/" + pages));
        menu.inventory = inv;
        for (int i = 0; i < 45 && menu.page * 45 + i < ids.size(); i++) {
            inv.setItem(i, configManager.buildItem(ids.get(menu.page * 45 + i), 1));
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
            if (id.equals(configManager.getItemId(item))) found += item.getAmount();
        }
        if (found < amount) return false;
        for (ItemStack item : contents) {
            if (amount <= 0) break;
            if (!id.equals(configManager.getItemId(item))) continue;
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

        ItemDisplay display = displayOf(base, blockId);
        openMenu(p, sec, blockId, display);
    }

    /**
     * Открывает меню блока без привязки к установленному блоку (например, по ПКМ предметом в руке).
     */
    public void openItemMenu(Player p, String blockId) {
        org.bukkit.configuration.ConfigurationSection sec = getConfig().getConfigurationSection("blocks." + blockId);
        if (sec == null || !"MENU".equals(sec.getString("action", "MENU"))) return;
        openMenu(p, sec, blockId, null);
    }

    private void openMenu(Player p, org.bukkit.configuration.ConfigurationSection sec, String blockId, ItemDisplay display) {
        Menu menu = new Menu(blockId, display, blockId);
        Inventory inv = Bukkit.createInventory(menu, 9, color(sec.getString("name")));
        menu.inventory = inv;

        if ("MENU".equals(sec.getString("action", "MENU"))) {
            List<String> list = sec.getStringList("menu_items");
            for (int i = 0; i < Math.min(list.size(), 9); i++) {
                inv.setItem(i, configManager.buildItem(list.get(i), 1));
            }
        } else {
            org.bukkit.configuration.ConfigurationSection crafts = sec.getConfigurationSection("crafts");
            if (crafts != null) {
                int slot = 0;
                for (String key : crafts.getKeys(false)) {
                    org.bukkit.configuration.ConfigurationSection c = crafts.getConfigurationSection(key);
                    if (c == null || slot >= 9) continue;
                    ItemStack icon = configManager.buildItem(c.getString("result"), c.getInt("result_amount", 1));
                    if (icon == null) continue;
                    ItemMeta m = icon.getItemMeta();
                    m.lore(List.of(color("&7Требуется: &f" + c.getString("cost_item") + " x" + c.getInt("cost_amount", 1))));
                    configManager.setCraftKey(icon, key);
                    icon.setItemMeta(m);
                    inv.setItem(slot++, icon);
                }
            }
        }
        
        // Добавляем кнопку демонтажа в последний слот (слот 8 для 9-слотового меню)
        if (display != null) {
            ItemStack pickupButton = new ItemStack(Material.RED_DYE);
            ItemMeta meta = pickupButton.getItemMeta();
            meta.displayName(color("&cЗабрать блок"));
            meta.getPersistentDataContainer().set(new NamespacedKey(this, "pickup_block"), PersistentDataType.STRING, blockId);
            pickupButton.setItemMeta(meta);
            inv.setItem(8, pickupButton);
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
        
        // Добавляем кнопку демонтажа в последний слот
        ItemStack pickupButton = new ItemStack(Material.RED_DYE);
        ItemMeta meta = pickupButton.getItemMeta();
        meta.displayName(color("&cЗабрать блок"));
        meta.getPersistentDataContainer().set(new NamespacedKey(this, "pickup_block"), PersistentDataType.STRING, id);
        pickupButton.setItemMeta(meta);
        st.inventory.setItem(st.inventory.getSize() - 1, pickupButton);
    }

    public void saveStorage(Storage st) {
        st.display.getPersistentDataContainer().set(new NamespacedKey(this, "contents"), PersistentDataType.BYTE_ARRAY,
                ItemStack.serializeItemsAsBytes(st.inventory.getContents()));
    }

    public ItemDisplay displayOf(Entity base, String id) {
        // Поиск ItemDisplay с радиусом 0.85 для 100% точности (соответствует стандарту GUI)
        for (Entity en : base.getNearbyEntities(0.85, 0.85, 0.85)) {
            if (en instanceof ItemDisplay d && id.equals(d.getPersistentDataContainer()
                    .get(new NamespacedKey(this, "block_id"), PersistentDataType.STRING))) return d;
        }
        return null;
    }

    public void breakFurniture(Player p, ItemDisplay display, String id) {
        if (display == null) return;

        Location loc = display.getLocation().getBlock().getLocation();
        var check = new org.bukkit.event.block.BlockBreakEvent(display.getLocation().getBlock(), p);
        check.setDropItems(false);
        if (!check.callEvent() || !display.isValid()) return;

        Location drop = loc.clone().add(0.5, 0.3, 0.5);
        ItemStack item = configManager.buildItem(id, 1);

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

    public void pickupBlock(Player p, ItemDisplay display, String blockId) {
        if (display == null || !display.isValid()) return;
        if (blockId == null) return;

        // Проверяем, что это хранилище и оно пустое
        Storage st = openStorage.remove(display.getUniqueId());
        if (st != null) {
            // Это хранилище - проверяем, что в нем нет предметов (кроме кнопки демонтажа)
            boolean isEmpty = true;
            for (ItemStack item : st.inventory.getContents()) {
                if (item != null && !item.isEmpty()) {
                    String pickupTag = item.getItemMeta().getPersistentDataContainer()
                            .get(new NamespacedKey(this, "pickup_block"), PersistentDataType.STRING);
                    if (pickupTag == null) {
                        isEmpty = false;
                        break;
                    }
                }
            }
            if (!isEmpty) {
                p.sendMessage(color("&cСначала заберите все вещи изнутри!"));
                p.openInventory(st.inventory);
                return;
            }
            saveStorage(st);
            new ArrayList<>(st.inventory.getViewers()).forEach(HumanEntity::closeInventory);
        }

        // Проверяем свободный слот
        if (p.getInventory().firstEmpty() == -1) {
            p.sendMessage(color("&cОсвободите хотя бы один слот в инвентаре, чтобы забрать блок!"));
            return;
        }

        Location loc = display.getLocation().getBlock().getLocation();
        var check = new org.bukkit.event.block.BlockBreakEvent(display.getLocation().getBlock(), p);
        check.setDropItems(false);
        if (!check.callEvent() || !display.isValid()) return;

        Location drop = loc.clone().add(0.5, 0.3, 0.5);
        ItemStack item = configManager.buildItem(blockId, 1);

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

        if (p.getGameMode() != GameMode.CREATIVE && item != null) {
            p.getInventory().addItem(item);
        }
        drop.getWorld().playSound(drop, Sound.ENTITY_ITEM_PICKUP, 0.5f, 1f);
        p.closeInventory();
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
        reloads.remove(e.getPlayer().getUniqueId());
        cancelReload(e.getPlayer(), false);
        e.getDrops().forEach(it -> setAimModel(it, false));
        for (ItemStack it : e.getPlayer().getInventory().getContents()) setAimModel(it, false);
    }

    @EventHandler
    public void onProjectileLaunch(ProjectileLaunchEvent e) {
        if (e.getEntity() instanceof Snowball snowball) {
            if (snowball.getPersistentDataContainer().has(new NamespacedKey(this, "is_bullet"), PersistentDataType.INTEGER)) {
                snowball.setGravity(false);
            }
        }
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent e) {
        if (e.getEntity() instanceof Snowball snowball) {
            if (snowball.getPersistentDataContainer().has(new NamespacedKey(this, "is_bullet"), PersistentDataType.INTEGER)) {
                double damage = snowball.getPersistentDataContainer()
                        .getOrDefault(new NamespacedKey(this, "bullet_damage"), PersistentDataType.DOUBLE, 6.5);
                double headshotMult = snowball.getPersistentDataContainer()
                        .getOrDefault(new NamespacedKey(this, "bullet_headshot_mult"), PersistentDataType.DOUBLE, 1.8);

                if (e.getHitEntity() instanceof LivingEntity target) {
                    if (e.getHitBlock() == null || e.getHitBlockFace() == null) {
                        boolean headshot = snowball.getLocation().getY() >= target.getEyeLocation().getY() - 0.35;
                        if (headshot) damage *= headshotMult;
                        target.setNoDamageTicks(0);
                        Entity damager = snowball.getShooter() instanceof Entity ent ? ent : null;
                        target.damage(damage, damager);
                    }
                }
            }
        }
    }
}
