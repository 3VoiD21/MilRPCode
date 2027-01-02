package com.milrp;

import com.milrp.api.IconAPI;
import com.milrp.commands.MilRPCommand;
import com.milrp.data.BlockData;
import com.milrp.data.GunData;
import com.milrp.furniture.FurnitureEntity;
import com.milrp.furniture.FurnitureManager;
import com.milrp.furniture.FurnitureListener;
import com.milrp.gui.MenuListener;
import com.milrp.listeners.BlockListener;
import com.milrp.listeners.ChatListener;
import com.milrp.listeners.HUDListener;
import com.milrp.listeners.ItemUseListener;
import com.milrp.listeners.PlayerStateListener;
import com.milrp.managers.ConfigManager;
import com.milrp.mechanics.ActionExecutor;
import com.milrp.glyphs.GlyphManager;
import com.milrp.weapons.GunListener;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import net.kyori.adventure.key.Key;


import java.util.*;
import java.util.stream.Collectors;
import java.util.UUID;

public class MilRPItems extends JavaPlugin {

    private ConfigManager configManager;
    private ActionExecutor actionExecutor;
    private MilRPCommand milRPCommand;
    private BlockListener blockListener;
    private ItemUseListener itemUseListener;
    private MenuListener menuListener;
    private GunListener gunListener;
    private PlayerStateListener playerStateListener;
    private ChatListener chatListener;
    private HUDListener hudListener;
    private FurnitureListener furnitureListener;
    
    // Furniture Manager
    private FurnitureManager furnitureManager;
    // Glyph Manager
    private GlyphManager glyphManager;
    private IconAPI iconAPI;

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

    public GunListener getGunListener() {
        return gunListener;
    }
    
    public GlyphManager getGlyphManager() {
        return glyphManager;
    }
    
    public IconAPI getIconAPI() {
        return iconAPI;
    }
    
    public FurnitureManager getFurnitureManager() {
        return furnitureManager;
    }
    
    public FurnitureListener getFurnitureListener() {
        return furnitureListener;
    }
    
    // ===================== ICON REGISTRATION =====================
    
    /**
     * Регистрирует иконки из конфига.
     */
    public void registerIconsFromConfig() {
        // Регистрация иконок предметов
        org.bukkit.configuration.ConfigurationSection itemsSec = getConfig().getConfigurationSection("items");
        if (itemsSec != null) {
            for (String key : itemsSec.getKeys(false)) {
                String model = itemsSec.getString(key + ".model");
                if (model != null && !model.isEmpty()) {
                    glyphManager.registerIcon(model);
                }
            }
        }
        
        // Регистрация иконок оружия
        org.bukkit.configuration.ConfigurationSection weaponsSec = getConfig().getConfigurationSection("weapons");
        if (weaponsSec != null) {
            for (String key : weaponsSec.getKeys(false)) {
                String model = weaponsSec.getString(key + ".model");
                String aimModel = weaponsSec.getString(key + ".aim_model");
                String bulletModel = weaponsSec.getString(key + ".bullet_model");
                
                if (model != null && !model.isEmpty()) {
                    glyphManager.registerIcon(model);
                }
                if (aimModel != null && !aimModel.isEmpty()) {
                    glyphManager.registerIcon(aimModel);
                }
                if (bulletModel != null && !bulletModel.isEmpty()) {
                    glyphManager.registerIcon(bulletModel);
                }
            }
        }
        
        // Регистрация иконок мечей
        org.bukkit.configuration.ConfigurationSection meleeSec = getConfig().getConfigurationSection("melee");
        if (meleeSec != null) {
            for (String key : meleeSec.getKeys(false)) {
                String model = meleeSec.getString(key + ".model");
                if (model != null && !model.isEmpty()) {
                    glyphManager.registerIcon(model);
                }
            }
        }
        
        // Регистрация иконок блоков
        org.bukkit.configuration.ConfigurationSection blocksSec = getConfig().getConfigurationSection("blocks");
        if (blocksSec != null) {
            for (String key : blocksSec.getKeys(false)) {
                String model = blocksSec.getString(key + ".model");
                if (model != null && !model.isEmpty()) {
                    glyphManager.registerIcon(model);
                }
            }
        }
    }

    // ===================== WEAPON CONFIGURATION =====================

    /**
     * Обновляет все оружие у всех игроков при изменении параметров через команды.
     * Перевыдаёт предметы с актуальными настройками.
     */
    public void updateAllGuns() {
        configManager.updateAllGuns();
    }

    // ===================== CORE METHODS =====================

    @Override
    public void onEnable() {
        saveDefaultConfig();

        configManager = new ConfigManager(this);
        actionExecutor = new ActionExecutor(this);
        milRPCommand = new MilRPCommand(this, configManager);
        furnitureManager = new FurnitureManager(this);
        blockListener = new BlockListener(this, configManager);
        itemUseListener = new ItemUseListener(this, configManager, actionExecutor);
        menuListener = new MenuListener(this, configManager);
        gunListener = new GunListener(this, configManager, actionExecutor);
        playerStateListener = new PlayerStateListener(this);
        
        // Инициализация Glyph Manager и API
        glyphManager = new GlyphManager(this);
        iconAPI = new IconAPI(this, glyphManager);
        
        // Регистрация иконок из конфига
        registerIconsFromConfig();
        
        // Инициализация слушателей
        chatListener = new ChatListener(this, glyphManager);
        hudListener = new HUDListener(this, glyphManager);

        getServer().getPluginManager().registerEvents(blockListener, this);
        getServer().getPluginManager().registerEvents(itemUseListener, this);
        getServer().getPluginManager().registerEvents(menuListener, this);
        getServer().getPluginManager().registerEvents(gunListener, this);
        getServer().getPluginManager().registerEvents(playerStateListener, this);
        getServer().getPluginManager().registerEvents(chatListener, this);
        getServer().getPluginManager().registerEvents(hudListener, this);

        // Инициализация Furniture Listener
        furnitureListener = new FurnitureListener(this, furnitureManager);
        getServer().getPluginManager().registerEvents(furnitureListener, this);
        
        getServer().getScheduler().runTaskTimer(this, this::updateAim, 1L, 2L);
        Objects.requireNonNull(getCommand("milrp")).setExecutor(milRPCommand);
        Objects.requireNonNull(getCommand("milrp")).setTabCompleter(milRPCommand);
    }

    @Override
    public void onDisable() {
        reloads.values().forEach(BukkitTask::cancel);
        reloads.clear();
        if (gunListener != null) gunListener.clearBullets();
        for (Player pl : getServer().getOnlinePlayers()) {
            for (ItemStack it : pl.getInventory().getContents()) setAimModel(it, false);
        }
        for (Storage st : new ArrayList<>(openStorage.values())) {
            saveStorage(st);
            new ArrayList<>(st.inventory.getViewers()).forEach(HumanEntity::closeInventory);
        }
        openStorage.clear();
        
        // Очистка кэша иконок
        if (glyphManager != null) {
            glyphManager.clearCache();
        }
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
                GunData gun = configManager.getGunByStack(item);
                if (gun == null) continue;
                boolean aiming = i == heldSlot && p.isSneaking() && !reloads.containsKey(p.getUniqueId());
                setAimModel(item, aiming);
                int zoom = gun.zoomLevel();
                if (aiming && zoom > 0) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 10, zoom - 1, false, false, false));
                }
            }
        }
    }

    public void setAimModel(ItemStack item, boolean aiming) {
        GunData gun = configManager.getGunByStack(item);
        if (gun == null) return;
        Key model = aiming ? gun.aimModel() : gun.model();
        if (model == null) return;
        NamespacedKey key = NamespacedKey.fromString(model.asString());
        if (key == null) return;
        ItemMeta meta = item.getItemMeta();
        if (meta == null || key.equals(meta.getItemModel())) return;
        meta.setItemModel(key);
        item.setItemMeta(meta);
    }

    // ===================== BLOCK/DATA METHODS =====================

    public boolean hasBlockId(ItemStack item) {
        String type = configManager.getItemType(item);
        String id = configManager.getItemId(item);
        if ("BLOCK".equals(type) && id != null) return true;
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(new NamespacedKey(this, "block_id"), PersistentDataType.STRING);
    }

    /**
     * Проверяет, является ли сущность кастомной мебелью.
     */
    public boolean isFurniture(org.bukkit.entity.Entity entity) {
        if (entity == null || !entity.isValid()) return false;
        var pdc = entity.getPersistentDataContainer();
        return pdc.has(new NamespacedKey(this, "block_id")) || pdc.has(new NamespacedKey(this, "furniture_type"));
    }

    public String getBlockId(ItemStack item) {
        String type = configManager.getItemType(item);
        String id = configManager.getItemId(item);
        if ("BLOCK".equals(type) && id != null) return id;
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(new NamespacedKey(this, "block_id"), PersistentDataType.STRING);
    }

    public void openCatalog(Player p, int page) {
        List<String> ids = new ArrayList<>();
        for (String section : Arrays.asList("items", "weapons", "melee", "blocks")) {
            org.bukkit.configuration.ConfigurationSection sec = getConfig().getConfigurationSection(section);
            if (sec != null) ids.addAll(sec.getKeys(false));
        }
        int pages = Math.max(1, (ids.size() + 44) / 45);
        Menu menu = new Menu(null, null, null);
        menu.page = Math.max(0, Math.min(page, pages - 1));
        
        // Заголовок с кастомной текстурой
        Component title = Component.text()
                .append(Component.text("\uF820catalog\uF821")
                        .font(net.kyori.adventure.key.Key.key("milrp", "gui_frame"))
                        .color(net.kyori.adventure.text.format.NamedTextColor.WHITE))
                .append(color("&8Предметы MilRP " + (menu.page + 1) + "/" + pages))
                .build();
        
        Inventory inv = Bukkit.createInventory(menu, 54, title);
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

        ItemDisplay display = null;
        
        // Если base - это Interaction-сущность, ищем связанный ItemDisplay
        if (base instanceof Interaction interaction) {
            display = findItemDisplayByInteraction(interaction, blockId);
            
            // Сохраняем display_uuid в PDC Interaction, если его нет
            if (display != null) {
                var pdc = interaction.getPersistentDataContainer();
                String existingDisplayUuid = pdc.get(new NamespacedKey(this, "display_uuid"), PersistentDataType.STRING);
                if (existingDisplayUuid == null) {
                    pdc.set(new NamespacedKey(this, "display_uuid"), PersistentDataType.STRING, 
                            String.valueOf(display.getUniqueId()));
                }
            }
        } else if (base instanceof ItemDisplay displayBase) {
            display = displayBase;
        } else {
            display = displayOf(base, blockId);
        }
        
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
        
        // Получаем BlockData для titleGlyph
        BlockData blockData = configManager.getBlock(blockId);
        String titleGlyph = blockData != null ? blockData.titleGlyph() : "";
        
        // Формируем заголовок с кастомной текстурой
        Component title = color(sec.getString("name"));
        if (!titleGlyph.isEmpty()) {
            title = Component.text()
                    .append(Component.text("\uF810" + titleGlyph + "\uF811")
                            .font(net.kyori.adventure.key.Key.key("milrp", "gui_frame"))
                            .color(net.kyori.adventure.text.format.NamedTextColor.WHITE))
                    .append(title)
                    .build();
        }
        
        Inventory inv = Bukkit.createInventory(menu, 9, title);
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
        ItemDisplay display = null;
        
        // Если base - это Interaction-сущность, ищем связанный ItemDisplay
        if (base instanceof Interaction interaction) {
            display = findItemDisplayByInteraction(interaction, id);
            
            // Сохраняем display_uuid в PDC Interaction, если его нет
            if (display != null) {
                var pdc = interaction.getPersistentDataContainer();
                String existingDisplayUuid = pdc.get(new NamespacedKey(this, "display_uuid"), PersistentDataType.STRING);
                if (existingDisplayUuid == null) {
                    pdc.set(new NamespacedKey(this, "display_uuid"), PersistentDataType.STRING, 
                            String.valueOf(display.getUniqueId()));
                }
            }
        } else {
            display = displayOf(base, id);
        }
        
        if (display == null) {
            // base может уже быть самим ItemDisplay
            if (base instanceof ItemDisplay d && d.isValid()) {
                display = d;
            } else {
                return;
            }
        }
        Storage existing = openStorage.get(display.getUniqueId());
        if (existing != null && !existing.inventory.getViewers().isEmpty()) {
            p.sendMessage(color("&cЭтот ящик уже открыт другим игроком!"));
            return;
        }
        Storage st = existing;
        if (st == null) {
            st = new Storage();
            st.display = display;
            int rows = Math.max(1, Math.min(6, sec.getInt("rows", 3)));
            
            // Получаем BlockData для titleGlyph
            BlockData blockData = configManager.getBlock(id);
            String titleGlyph = blockData != null ? blockData.titleGlyph() : "";
            
            // Формируем заголовок с кастомной текстурой
            Component title = color(sec.getString("name"));
            String glyph = sec.getString("gui_glyph", "");
            if (!glyph.isEmpty()) {
                title = Component.text()
                        .append(Component.text("\uF801" + glyph + "\uF802")
                                .font(net.kyori.adventure.key.Key.key("milrp", "gui"))
                                .color(net.kyori.adventure.text.format.NamedTextColor.WHITE))
                        .append(title).build();
            }
            if (!titleGlyph.isEmpty()) {
                title = Component.text()
                        .append(Component.text("\uF810" + titleGlyph + "\uF811")
                                .font(net.kyori.adventure.key.Key.key("milrp", "gui_frame"))
                                .color(net.kyori.adventure.text.format.NamedTextColor.WHITE))
                        .append(title)
                        .build();
            }
            st.inventory = Bukkit.createInventory(st, rows * 9, title);
            byte[] saved = display.getPersistentDataContainer().get(storageKey(), PersistentDataType.BYTE_ARRAY);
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

        // Кнопка демонтажа в последний слот (не сохраняется в PDC)
        ItemStack pickupButton = new ItemStack(Material.RED_DYE);
        ItemMeta meta = pickupButton.getItemMeta();
        meta.displayName(color("&cЗабрать блок"));
        meta.getPersistentDataContainer().set(new NamespacedKey(this, "pickup_block"), PersistentDataType.STRING, id);
        pickupButton.setItemMeta(meta);
        st.inventory.setItem(st.inventory.getSize() - 1, pickupButton);

        p.openInventory(st.inventory);
    }

    public void saveStorage(Storage st) {
        if (st == null || st.display == null || st.inventory == null) return;
        // Не сохраняем служебную кнопку демонтажа в PDC хранилища
        st.inventory.setItem(st.inventory.getSize() - 1, null);
        st.display.getPersistentDataContainer().set(storageKey(), PersistentDataType.BYTE_ARRAY,
                ItemStack.serializeItemsAsBytes(st.inventory.getContents()));
    }

    private NamespacedKey storageKey() {
        return new NamespacedKey(this, "contents");
    }

    public ItemDisplay displayOf(Entity base, String id) {
        if (base == null || id == null) return null;
        // item_id совпадает с block_id (buildBlockItem пишет item_id)
        NamespacedKey key = new NamespacedKey(this, "block_id");
        
        // Если base - это Interaction, ищем ItemDisplay по display_uuid
        if (base instanceof Interaction interaction) {
            var pdc = interaction.getPersistentDataContainer();
            String displayUuid = pdc.get(new NamespacedKey(this, "display_uuid"), PersistentDataType.STRING);
            if (displayUuid != null) {
                try {
                    Entity entity = interaction.getWorld().getEntity(UUID.fromString(displayUuid));
                    if (entity instanceof ItemDisplay d && d.isValid() && 
                        id.equals(d.getPersistentDataContainer().get(key, PersistentDataType.STRING))) {
                        return d;
                    }
                } catch (IllegalArgumentException e) {
                    // Неверный UUID, игнорируем
                }
            }
        }
        
        if (base instanceof ItemDisplay d && d.isValid()) {
            String baseId = d.getPersistentDataContainer().get(key, PersistentDataType.STRING);
            if (id.equals(baseId)) return d;
        }
        // Поиск ItemDisplay с радиусом 0.85 для 100% точности (соответствует стандарту GUI)
        for (Entity en : base.getNearbyEntities(0.85, 0.85, 0.85)) {
            if (en instanceof ItemDisplay d && id.equals(d.getPersistentDataContainer().get(key, PersistentDataType.STRING))) {
                return d;
            }
        }
        return null;
    }

    /**
     * Поиск ItemDisplay по связанной Interaction-сущности.
     * Используется для мебели с использованием Interaction-сущностей.
     */
    public ItemDisplay findItemDisplayByInteraction(Interaction interaction, String blockId) {
        var pdc = interaction.getPersistentDataContainer();
        
        // Сначала пытаемся найти по display_uuid (новый способ)
        String displayUuid = pdc.get(new NamespacedKey(this, "display_uuid"), PersistentDataType.STRING);
        if (displayUuid != null) {
            try {
                Entity entity = interaction.getWorld().getEntity(UUID.fromString(displayUuid));
                if (entity instanceof ItemDisplay d && d.isValid() && 
                    blockId.equals(d.getPersistentDataContainer().get(
                        new NamespacedKey(this, "block_id"), PersistentDataType.STRING))) {
                    return d;
                }
            } catch (IllegalArgumentException e) {
                // Неверный UUID, игнорируем
            }
        }
        
        // Фоллбэк: поиски по interaction_id (старый способ для совместимости)
        String interactionId = pdc.get(new NamespacedKey(this, "interaction_id"), PersistentDataType.STRING);
        if (interactionId != null) {
            try {
                Entity entity = interaction.getWorld().getEntity(UUID.fromString(interactionId));
                if (entity instanceof ItemDisplay d && d.isValid() && 
                    blockId.equals(d.getPersistentDataContainer().get(
                        new NamespacedKey(this, "block_id"), PersistentDataType.STRING))) {
                    return d;
                }
            } catch (IllegalArgumentException e) {
                // Неверный UUID, игнорируем
            }
        }
        
        // Поиск ItemDisplay по block_id в радиусе 1.5 (для надежности)
        Location loc = interaction.getLocation();
        for (Entity en : loc.getWorld().getNearbyEntities(loc, 1.5, 1.5, 1.5)) {
            if (en instanceof ItemDisplay d && blockId.equals(d.getPersistentDataContainer().get(
                    new NamespacedKey(this, "block_id"), PersistentDataType.STRING))) {
                return d;
            }
        }
        
        return null;
    }

    /**
     * Убирает структурный блок (NOTE_BLOCK/BARRIER), относящийся к данному дисплею.
     * Ищет блоки в радиусе ~1 блока от дисплея и удаляет только те, рядом с центром
     * которых есть ItemDisplay с тем же block_id, чтобы не задеть чужие блоки.
     * Также удаляет связанные Interaction-сущности для мебели нестандартного размера.
     */
    public void removeStructure(ItemDisplay display, String blockId) {
        if (display == null || blockId == null) return;
        World world = display.getWorld();
        Location base = display.getLocation();
        NamespacedKey key = new NamespacedKey(this, "block_id");
        
        // Сначала пытаемся найти Interaction по display_uuid (новый способ)
        String displayUuid = display.getPersistentDataContainer().get(
                new NamespacedKey(this, "display_uuid"), PersistentDataType.STRING);
        if (displayUuid != null) {
            try {
                Entity entity = world.getEntity(UUID.fromString(displayUuid));
                if (entity != null && entity.isValid()) {
                    entity.remove();
                }
            } catch (IllegalArgumentException e) {
                // Неверный UUID, игнорируем
            }
        }
        
        // Фоллбэк: поиски по interaction_id (старый способ для совместимости)
        String interactionId = display.getPersistentDataContainer().get(
                new NamespacedKey(this, "interaction_id"), PersistentDataType.STRING);
        if (interactionId != null) {
            try {
                UUID uuid = UUID.fromString(interactionId);
                Entity entity = world.getEntity(uuid);
                if (entity != null && entity.isValid()) {
                    entity.remove();
                }
            } catch (IllegalArgumentException e) {
                // Неверный UUID, игнорируем
            }
        }
        
        int cx = base.getBlockX(), cy = base.getBlockY(), cz = base.getBlockZ();
        for (int x = -1; x <= 1; x++) {
            for (int y = -1; y <= 1; y++) {
                for (int z = -1; z <= 1; z++) {
                    Block block = world.getBlockAt(cx + x, cy + y, cz + z);
                    Material type = block.getType();
                    if (type != Material.NOTE_BLOCK && type != Material.BARRIER) continue;
                    Location center = block.getLocation().add(0.5, 0.5, 0.5);
                    if (center.distanceSquared(base) > 1.2) continue;
                    boolean belongs = false;
                    for (Entity en : world.getNearbyEntities(center, 0.85, 0.85, 0.85)) {
                        if (en instanceof ItemDisplay d && blockId.equals(d.getPersistentDataContainer().get(key, PersistentDataType.STRING))) {
                            belongs = true;
                            break;
                        }
                    }
                    if (belongs) block.setType(Material.AIR);
                }
            }
        }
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
        byte[] contents = pdc.get(storageKey(), PersistentDataType.BYTE_ARRAY);
        if (contents != null) {
            for (ItemStack content : ItemStack.deserializeItemsFromBytes(contents)) {
                if (content != null && !content.isEmpty()) drop.getWorld().dropItemNaturally(drop, content);
            }
        }

        byte[] original = pdc.get(new NamespacedKey(this, "item"), PersistentDataType.BYTE_ARRAY);
        if (original != null) item = ItemStack.deserializeBytes(original);

        removeStructure(display, id);
        display.remove();

        if (p.getGameMode() != GameMode.CREATIVE && item != null) drop.getWorld().dropItemNaturally(drop, item);
        drop.getWorld().playSound(drop, Sound.BLOCK_WOOD_BREAK, 1f, 1f);
    }

    public void pickupBlock(Player p, ItemDisplay display, String blockId) {
        if (display == null || !display.isValid()) return;
        if (blockId == null) return;

        // Проверяем, что это хранилище и оно пустое
        Storage st = openStorage.get(display.getUniqueId());
        if (st != null) {
            // Это хранилище - проверяем, что в нем нет предметов (кроме кнопки демонтажа)
            boolean isEmpty = true;
            ItemStack[] contents = st.inventory.getContents();
            for (int i = 0; i < contents.length; i++) {
                ItemStack item = contents[i];
                if (i == st.inventory.getSize() - 1) continue; // кнопка демонтажа
                if (item != null && !item.isEmpty()) {
                    isEmpty = false;
                    break;
                }
            }
            if (!isEmpty) {
                p.sendMessage(color("&cСначала заберите все вещи изнутри!"));
                p.openInventory(st.inventory);
                return;
            }
            // Проверяем свободный слот до удаления хранилища из карты
            if (p.getInventory().firstEmpty() == -1) {
                p.sendMessage(color("&cОсвободите хотя бы один слот в инвентаре, чтобы забрать блок!"));
                return;
            }
            openStorage.remove(display.getUniqueId());
            st.inventory.clear();
            saveStorage(st);
            new ArrayList<>(st.inventory.getViewers()).forEach(HumanEntity::closeInventory);
        } else if (p.getInventory().firstEmpty() == -1) {
            // Проверяем свободный слот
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
        byte[] contents = pdc.get(storageKey(), PersistentDataType.BYTE_ARRAY);
        if (contents != null) {
            for (ItemStack content : ItemStack.deserializeItemsFromBytes(contents)) {
                if (content != null && !content.isEmpty()) drop.getWorld().dropItemNaturally(drop, content);
            }
        }

        byte[] original = pdc.get(new NamespacedKey(this, "item"), PersistentDataType.BYTE_ARRAY);
        if (original != null) item = ItemStack.deserializeBytes(original);

        removeStructure(display, blockId);
        display.remove();

        if (p.getGameMode() != GameMode.CREATIVE && item != null) {
            p.getInventory().addItem(item);
        }
        drop.getWorld().playSound(drop, Sound.ENTITY_ITEM_PICKUP, 0.5f, 1f);
        p.closeInventory();
    }
}
