package com.milrp.managers;

import com.google.common.collect.ImmutableMap;
import com.milrp.MilRPItems;
import com.milrp.data.BlockData;
import com.milrp.data.GunData;
import com.milrp.data.ItemData;
import com.milrp.data.MeleeData;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ConfigManager {

    private final MilRPItems plugin;
    private final Map<String, ItemData> itemsCache = new ConcurrentHashMap<>();
    private final Map<String, GunData> weaponsCache = new ConcurrentHashMap<>();
    private final Map<String, MeleeData> meleeCache = new ConcurrentHashMap<>();
    private final Map<String, BlockData> blocksCache = new ConcurrentHashMap<>();

    public Component color(String s) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(s == null ? "" : s);
    }

    // ===================== CACHE MANAGEMENT =====================

    public void loadAllConfigs() {
        itemsCache.clear();
        weaponsCache.clear();
        meleeCache.clear();
        blocksCache.clear();

        loadItems();
        loadWeapons();
        loadMelee();
        loadBlocks();
    }

    public void reload() {
        plugin.reloadConfig();
        loadAllConfigs();
    }

    // ===================== LOADING METHODS =====================

    private void loadItems() {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("items");
        if (section == null) return;

        for (String id : section.getKeys(false)) {
            ConfigurationSection itemSec = section.getConfigurationSection(id);
            if (itemSec == null) continue;

            Material material = Material.matchMaterial(itemSec.getString("material", "PAPER"));
            String name = itemSec.getString("name", id);
            Key model = parseKey(itemSec.getString("model"));

            String type = itemSec.getString("type", "ITEM");
            int stackSize = itemSec.getInt("stack_size", 64);

            List<ItemData.Action> useActions = parseActions(itemSec.getConfigurationSection("use"));

            ItemData data = new ItemData(id, material, name, model, type, stackSize, useActions);
            itemsCache.put(id, data);
        }
    }

    private void loadWeapons() {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("weapons");
        if (section == null) return;

        for (String id : section.getKeys(false)) {
            ConfigurationSection weaponSec = section.getConfigurationSection(id);
            if (weaponSec == null) continue;

            Material material = Material.matchMaterial(weaponSec.getString("material", "IRON_HORSE_ARMOR"));
            String name = weaponSec.getString("name", id);
            Key model = parseKey(weaponSec.getString("model"));
            Key aimModel = parseKey(weaponSec.getString("aim_model"));

            String ammoId = weaponSec.getString("ammo_id", "");
            int magSize = weaponSec.getInt("mag_size", 30);
            double reloadTime = weaponSec.getDouble("reload_time", 2.5);
            int fireRate = weaponSec.getInt("fire_rate", 3);

            double damage = weaponSec.getDouble("damage", 6.5);
            double headshotMultiplier = weaponSec.getDouble("headshot_multiplier", 1.8);
            double range = weaponSec.getDouble("range", 80.0);
            double spread = weaponSec.getDouble("spread", 0.02);
            double aimSpread = weaponSec.getDouble("aim_spread", 0.005);
            double recoil = weaponSec.getDouble("recoil", 0.15);

            int zoomLevel = weaponSec.getInt("zoom_level", 2);

            String shootSound = weaponSec.getString("shoot_sound", "entity.firework_rocket.blast");
            String reloadSound = weaponSec.getString("reload_sound", "block.iron_door.open");
            String emptySound = weaponSec.getString("empty_sound", "block.lever.click");

            double bulletSpeed = weaponSec.getDouble("bullet_speed", 65.0);
            boolean gravity = weaponSec.getBoolean("bullet_gravity", false);
            Key bulletModel = parseKey(weaponSec.getString("bullet_model"));

            List<String> onHitActions = weaponSec.getStringList("on_hit_actions");

            GunData data = new GunData(
                    id, material, name, model, aimModel, ammoId, magSize, reloadTime,
                    fireRate, damage, headshotMultiplier, range, spread, aimSpread,
                    recoil, zoomLevel, shootSound, reloadSound, emptySound,
                    bulletSpeed, gravity, bulletModel, onHitActions
            );
            weaponsCache.put(id, data);
        }
    }

    private void loadMelee() {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("melee");
        if (section == null) return;

        for (String id : section.getKeys(false)) {
            ConfigurationSection meleeSec = section.getConfigurationSection(id);
            if (meleeSec == null) continue;

            Material material = Material.matchMaterial(meleeSec.getString("material", "IRON_SWORD"));
            String name = meleeSec.getString("name", id);
            Key model = parseKey(meleeSec.getString("model"));

            double damage = meleeSec.getDouble("damage", 7.0);
            double attackSpeed = meleeSec.getDouble("attack_speed", 1.6);

            List<String> onHitActions = meleeSec.getStringList("on_hit_actions");

            double launchStrength = meleeSec.getDouble("launch_strength", 0);
            int cooldownSeconds = meleeSec.getInt("cooldown", 5);

            List<String> effects = meleeSec.getStringList("effects");
            String sound = meleeSec.getString("sound");
            String particle = meleeSec.getString("particle");

            MeleeData data = new MeleeData(
                    id, material, name, model, damage, attackSpeed,
                    onHitActions, launchStrength, cooldownSeconds, effects, sound, particle
            );
            meleeCache.put(id, data);
        }
    }

    private void loadBlocks() {
        ConfigurationSection section = plugin.getConfig().getConfigurationSection("blocks");
        if (section == null) return;

        for (String id : section.getKeys(false)) {
            ConfigurationSection blockSec = section.getConfigurationSection(id);
            if (blockSec == null) continue;

            String name = blockSec.getString("name", id);
            Key model = parseKey(blockSec.getString("model"));
            String action = blockSec.getString("action", "MENU");
            List<String> menuItems = blockSec.getStringList("menu_items");
            int rows = blockSec.getInt("rows", 3);
            String guiGlyph = blockSec.getString("gui_glyph", "");
            String titleGlyph = blockSec.getString("title_glyph", "");
            int hits = blockSec.getInt("hits", 3);

            List<BlockData.CraftItem> crafts = new ArrayList<>();
            ConfigurationSection craftsSec = blockSec.getConfigurationSection("crafts");
            if (craftsSec != null) {
                for (String craftKey : craftsSec.getKeys(false)) {
                    ConfigurationSection craftSec = craftsSec.getConfigurationSection(craftKey);
                    if (craftSec != null) {
                        BlockData.CraftItem craft = new BlockData.CraftItem(
                                craftKey,
                                craftSec.getString("result", ""),
                                craftSec.getInt("result_amount", 1),
                                craftSec.getString("cost_item", ""),
                                craftSec.getInt("cost_amount", 1)
                        );
                        crafts.add(craft);
                    }
                }
            }

            BlockData data = new BlockData(
                    id, name, model, action, menuItems, crafts, rows, guiGlyph, titleGlyph, hits
            );
            blocksCache.put(id, data);
        }
    }

    private List<ItemData.Action> parseActions(ConfigurationSection useSec) {
        if (useSec == null) return List.of();

        int delay = Math.max(0, useSec.getInt("delay", 0));
        int cooldown = Math.max(0, useSec.getInt("cooldown", 0));
        boolean consume = useSec.getBoolean("consume", false);

        List<ItemData.Action> actions = new ArrayList<>();
        for (String actionStr : useSec.getStringList("actions")) {
            ItemData.Action action = parseActionString(actionStr, delay, cooldown, consume);
            if (action != null) actions.add(action);
        }

        // Backward compatibility: старые поля use.sound/effects/particle/launch
        if (actions.isEmpty()) {
            for (String line : useSec.getStringList("effects")) {
                ItemData.Action action = parseActionString("[effect] " + line, delay, cooldown, consume);
                if (action != null) actions.add(action);
            }
            String sound = useSec.getString("sound");
            if (sound != null && !sound.isBlank()) {
                String trimmedSound = sound.trim();
                // Позволяем указывать и "name", и "name volume pitch"
                String withParams = trimmedSound.split("\\s+").length >= 3 ? trimmedSound : trimmedSound + " 1.0 1.0";
                ItemData.Action action = parseActionString("[sound] " + withParams, delay, cooldown, consume);
                if (action != null) actions.add(action);
            }
            String particle = useSec.getString("particle");
            if (particle != null && !particle.isBlank()) {
                String value = particle.contains(":") ? particle.trim() : particle.trim() + " 20";
                ItemData.Action action = parseActionString("[particle] " + value, delay, cooldown, consume);
                if (action != null) actions.add(action);
            }
            double launch = useSec.getDouble("launch", 0);
            if (launch != 0) {
                ItemData.Action action = parseActionString("[launch] " + launch, delay, cooldown, consume);
                if (action != null) actions.add(action);
            }
        }

        return actions;
    }

    private ItemData.Action parseActionString(String action, int delay, int cooldown, boolean consume) {
        if (action == null || action.isEmpty()) return null;

        String trimmed = action.trim();

        // [sound] <звук> <громкость> <тон>
        if (trimmed.startsWith("[sound]")) {
            String value = trimmed.substring(7).trim();
            if (!value.isEmpty()) {
                return new ItemData.Action("sound", value, delay, cooldown, consume);
            }
        }
        // [effect] <эффект>:<секунды>:<уровень>
        else if (trimmed.startsWith("[effect]")) {
            return new ItemData.Action("effect", trimmed.substring(8).trim(), delay, cooldown, consume);
        }
        // [launch] <сила>
        else if (trimmed.startsWith("[launch]")) {
            return new ItemData.Action("launch", trimmed.substring(8).trim(), delay, cooldown, consume);
        }
        // [particle] <частица> <количество>
        else if (trimmed.startsWith("[particle]")) {
            return new ItemData.Action("particle", trimmed.substring(10).trim(), delay, cooldown, consume);
        }
        // [message] <текст>
        else if (trimmed.startsWith("[message]")) {
            return new ItemData.Action("message", trimmed.substring(9).trim(), delay, cooldown, consume);
        }
        // [console] <команда с %player%>
        else if (trimmed.startsWith("[console]")) {
            return new ItemData.Action("console", trimmed.substring(9).trim(), delay, cooldown, consume);
        }

        return null;
    }

    // ===================== GETTERS =====================

    public ItemData getItem(String id) {
        return itemsCache.get(id);
    }

    public GunData getGun(String id) {
        return weaponsCache.get(id);
    }

    public MeleeData getMelee(String id) {
        return meleeCache.get(id);
    }

    public BlockData getBlock(String id) {
        return blocksCache.get(id);
    }

    public ItemData getItemByStack(ItemStack item) {
        // Безопасно для старых стеков: смотрим только PDC item_id, материал не проверяем
        if (item == null || item.isEmpty() || !item.hasItemMeta()) return null;
        String id = getItemId(item);
        return id != null ? itemsCache.get(id) : null;
    }

    /**
     * Перевыдаёт предмет по актуальному шаблону из конфига (чинит старые стеки,
     * например патроны, выданные до смены материала на IRON_NUGGET).
     * Возвращает null, если предмет не относится к MilRP.
     */
    public ItemStack reissue(ItemStack old) {
        if (old == null || old.isEmpty()) return null;
        String id = getItemId(old);
        if (id == null) return null;
        ItemData itemData = itemsCache.get(id);
        if (itemData != null) {
            return buildStandardItem(itemData, old.getAmount());
        }
        GunData weapon = weaponsCache.get(id);
        if (weapon != null && "WEAPON".equals(getItemType(old))) {
            int ammo = getMagAmmo(old);
            ItemStack fresh = buildWeaponItem(weapon, old.getAmount());
            setMagAmmo(fresh, ammo);
            ItemMeta meta = fresh.getItemMeta();
            meta.displayName(color(weapon.name() + " &7(&e" + ammo + "/" + weapon.magSize() + "&7)"));
            fresh.setItemMeta(meta);
            return fresh;
        }
        return null;
    }

    public GunData getGunByStack(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String type = getItemType(item);
        if (!"WEAPON".equals(type)) return null;
        String id = getItemId(item);
        return id != null ? weaponsCache.get(id) : null;
    }

    public MeleeData getMeleeByStack(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String type = getItemType(item);
        if (!"MELEE".equals(type)) return null;
        String id = getItemId(item);
        return id != null ? meleeCache.get(id) : null;
    }

    public BlockData getBlockByStack(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String type = getItemType(item);
        if (!"BLOCK".equals(type)) return null;
        String id = getItemId(item);
        return id != null ? blocksCache.get(id) : null;
    }

    public boolean containsItem(String id) {
        return itemsCache.containsKey(id);
    }

    public boolean containsGun(String id) {
        return weaponsCache.containsKey(id);
    }

    public boolean containsMelee(String id) {
        return meleeCache.containsKey(id);
    }

    public boolean containsBlock(String id) {
        return blocksCache.containsKey(id);
    }

    public Map<String, ItemData> getItemsCache() {
        return ImmutableMap.copyOf(itemsCache);
    }

    public Map<String, GunData> getWeaponsCache() {
        return ImmutableMap.copyOf(weaponsCache);
    }

    public Map<String, MeleeData> getMeleeCache() {
        return ImmutableMap.copyOf(meleeCache);
    }

    public Map<String, BlockData> getBlocksCache() {
        return ImmutableMap.copyOf(blocksCache);
    }

    // ===================== DELEGATED ITEM MANAGER METHODS =====================

    public String getItemId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
    }

    public String getItemType(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(typeKey, PersistentDataType.STRING);
    }

    public String getCraftKey(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(new NamespacedKey(plugin, "craft_key"), PersistentDataType.STRING);
    }

    public void setCraftKey(ItemStack item, String value) {
        if (item == null || !item.hasItemMeta()) return;
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "craft_key"), PersistentDataType.STRING, value);
        item.setItemMeta(meta);
    }

    public void setMagAmmo(ItemStack item, int value) {
        if (item == null || !item.hasItemMeta()) return;
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "mag_ammo"), PersistentDataType.INTEGER, value);
        item.setItemMeta(meta);
    }

    public int getMagAmmo(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return 0;
        return item.getItemMeta().getPersistentDataContainer()
                .getOrDefault(new NamespacedKey(plugin, "mag_ammo"), PersistentDataType.INTEGER, 0);
    }

    public ItemStack buildItem(String id, int amount) {
        ItemData itemData = itemsCache.get(id);
        GunData weaponData = weaponsCache.get(id);
        BlockData blockData = blocksCache.get(id);
        MeleeData meleeData = meleeCache.get(id);

        if (itemData != null) {
            return buildStandardItem(itemData, amount);
        } else if (weaponData != null) {
            return buildWeaponItem(weaponData, amount);
        } else if (blockData != null) {
            return buildBlockItem(blockData, amount);
        } else if (meleeData != null) {
            return buildMeleeItem(meleeData, amount);
        }
        return null;
    }

    private ItemStack buildStandardItem(ItemData data, int amount) {
        ItemStack item = new ItemStack(data.material(), Math.max(1, Math.min(amount, Math.max(1, data.stackSize()))));
        ItemMeta meta = item.getItemMeta();
        meta.displayName(color(data.name()));
        if (data.model() != null) {
            NamespacedKey modelKey = NamespacedKey.fromString(data.model().asString());
            if (modelKey != null) meta.setItemModel(modelKey);
        }
        meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, data.id());
        meta.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, data.type());
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack buildWeaponItem(GunData data, int amount) {
        ItemStack item = new ItemStack(data.material(), amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(color(data.name() + " &7(&e" + data.magSize() + "/" + data.magSize() + "&7)"));
        if (data.model() != null) {
            NamespacedKey modelKey = NamespacedKey.fromString(data.model().asString());
            if (modelKey != null) meta.setItemModel(modelKey);
        }
        meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, data.id());
        meta.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, "WEAPON");
        meta.getPersistentDataContainer().set(new NamespacedKey(plugin, "mag_ammo"), PersistentDataType.INTEGER, data.magSize());
        item.setItemMeta(meta);
        return item;
    }

    /**
     * Обновляет отображение оружия у всех игроков при изменении параметров через команды.
     */
    public void updateAllGuns() {
        for (Player pl : plugin.getServer().getOnlinePlayers()) {
            for (int i = 0; i < pl.getInventory().getSize(); i++) {
                ItemStack item = pl.getInventory().getItem(i);
                if (item == null || !item.hasItemMeta()) continue;
                
                GunData gun = getGunByStack(item);
                if (gun == null) continue;
                
                // Обновляем отображение патронов
                int ammo = getMagAmmo(item);
                ItemMeta meta = item.getItemMeta();
                meta.displayName(color(gun.name() + " &7(&e" + ammo + "/" + gun.magSize() + "&7)"));
                pl.getInventory().setItem(i, item);
            }
        }
    }

    private ItemStack buildBlockItem(BlockData data, int amount) {
        ItemStack item = new ItemStack(Material.BARRIER, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(color(data.name()));
        if (data.model() != null) {
            NamespacedKey modelKey = NamespacedKey.fromString(data.model().asString());
            if (modelKey != null) meta.setItemModel(modelKey);
        }
        meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, data.id());
        meta.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, "BLOCK");
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack buildMeleeItem(MeleeData data, int amount) {
        ItemStack item = new ItemStack(data.material() != null ? data.material() : Material.IRON_SWORD, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(color(data.name()));
        if (data.model() != null) {
            NamespacedKey modelKey = NamespacedKey.fromString(data.model().asString());
            if (modelKey != null) meta.setItemModel(modelKey);
        }
        meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, data.id());
        meta.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, "MELEE");
        item.setItemMeta(meta);
        return item;
    }

    private Key parseKey(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return Key.key(raw.trim());
        } catch (IllegalArgumentException ex) {
            plugin.getLogger().warning("Некорректный ключ модели: " + raw);
            return null;
        }
    }

    private final NamespacedKey idKey;
    private final NamespacedKey typeKey;

    public ConfigManager(MilRPItems plugin) {
        this.plugin = plugin;
        this.idKey = new NamespacedKey(plugin, "item_id");
        this.typeKey = new NamespacedKey(plugin, "item_type");
    }
}
