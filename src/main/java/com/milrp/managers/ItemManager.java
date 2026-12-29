package com.milrp.managers;

import com.milrp.MilRPItems;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public class ItemManager {

    private final MilRPItems plugin;
    private NamespacedKey idKey;
    private NamespacedKey typeKey;

    public ItemManager(MilRPItems plugin) {
        this.plugin = plugin;
        this.idKey = new NamespacedKey(plugin, "item_id");
        this.typeKey = new NamespacedKey(plugin, "item_type");
    }

    public Component color(String s) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(s == null ? "" : s);
    }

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
        String type;
        org.bukkit.Material material;
        ConfigurationSection sec;
        
        if ((sec = plugin.getConfig().getConfigurationSection("items." + id)) != null) {
            type = sec.getString("type", "ITEM");
            material = org.bukkit.Material.matchMaterial(sec.getString("material", "PAPER"));
        } else if ((sec = plugin.getConfig().getConfigurationSection("weapons." + id)) != null) {
            type = "WEAPON";
            material = org.bukkit.Material.matchMaterial(sec.getString("material", "IRON_HORSE_ARMOR"));
        } else if ((sec = plugin.getConfig().getConfigurationSection("blocks." + id)) != null) {
            type = "BLOCK";
            material = org.bukkit.Material.BARRIER;
        } else {
            return null;
        }
        
        if (material == null) return null;

        ItemStack item = new ItemStack(material, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(color(sec.getString("name", id)));
        
        String model = sec.getString("model");
        if (model != null) {
            NamespacedKey key = NamespacedKey.fromString(model);
            if (key != null) meta.setItemModel(key);
        }
        
        meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, id);
        meta.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, type);
        
        if ("WEAPON".equals(type)) {
            meta.getPersistentDataContainer().set(
                    new NamespacedKey(plugin, "mag_ammo"), 
                    PersistentDataType.INTEGER, 
                    sec.getInt("mag_size", 30)
            );
        }
        
        item.setItemMeta(meta);
        return item;
    }

    public NamespacedKey getIdKey() {
        return idKey;
    }

    public NamespacedKey getTypeKey() {
        return typeKey;
    }
}
