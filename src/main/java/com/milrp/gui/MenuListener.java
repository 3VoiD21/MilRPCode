package com.milrp.gui;

import com.milrp.MilRPItems;
import com.milrp.managers.ConfigManager;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;

public class MenuListener implements Listener {

    private final MilRPItems plugin;
    private final ConfigManager configManager;

    public MenuListener(MilRPItems plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
    }

    @EventHandler
    public void onGuiClick(InventoryClickEvent e) {
        // Проверяем кнопку демонтажа (&cЗабрать блок) в любом GUI структурного блока
        if (e.getCurrentItem() != null) {
            String pickupBlock = e.getCurrentItem().getItemMeta().getPersistentDataContainer()
                .get(new NamespacedKey(plugin, "pickup_block"), PersistentDataType.STRING);
            if (pickupBlock != null) {
                e.setCancelled(true);
                // Определяем тип инвентаря и извлекаем нужные данные
                Inventory topInv = e.getView().getTopInventory();
                if (topInv.getHolder() instanceof com.milrp.MilRPItems.Storage st) {
                    plugin.pickupBlock((Player) e.getWhoClicked(), st.display, pickupBlock);
                } else if (topInv.getHolder() instanceof com.milrp.MilRPItems.Menu menu) {
                    plugin.pickupBlock((Player) e.getWhoClicked(), menu.display, pickupBlock);
                }
                return;
            }
        }
        
        if (!(e.getView().getTopInventory().getHolder() instanceof com.milrp.MilRPItems.Menu menu)) {
            // Это не меню и не хранилище с кнопкой демонтажа
            return;
        }
        e.setCancelled(true); // в нашем меню нельзя ничего перекладывать
        if (e.getClickedInventory() != e.getView().getTopInventory()) return;
        if (!(e.getWhoClicked() instanceof org.bukkit.entity.Player p)) return;
        ItemStack clicked = e.getCurrentItem();
        if (menu.blockId == null) {
            int slot = e.getSlot();
            if ((slot == 45 || slot == 53) && clicked != null) {
                int next = menu.page + (slot == 45 ? -1 : 1);
                plugin.getServer().getScheduler().runTask(plugin, () -> plugin.openCatalog(p, next));
                return;
            }
            String id = configManager.getItemId(clicked);
            if (id != null) plugin.give(p, configManager.buildItem(id, e.isShiftClick() ? clicked.getMaxStackSize() : 1));
            return;
        }
        String itemId = configManager.getItemId(clicked);
        if (itemId == null) return;

        String craft = configManager.getCraftKey(clicked);
        if (craft == null) {
            plugin.give(p, configManager.buildItem(itemId, 1));
            plugin.getServer().getScheduler().runTask(plugin, () -> p.closeInventory());
            return;
        }
        org.bukkit.configuration.ConfigurationSection c = plugin.getConfig()
                .getConfigurationSection("blocks." + menu.blockId + ".crafts." + craft);
        if (c == null) return;
        ItemStack result = configManager.buildItem(c.getString("result"), c.getInt("result_amount", 1));
        if (result == null) return;
        if (plugin.consume(p, c.getString("cost_item"), c.getInt("cost_amount", 1))) {
            plugin.give(p, result);
            p.playSound(p.getLocation(), Sound.BLOCK_ANVIL_USE, 1f, 1.2f);
        } else {
            p.sendMessage(plugin.color("&cНедостаточно ресурсов!"));
        }
    }

    @EventHandler
    public void onGuiDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof com.milrp.MilRPItems.Menu) e.setCancelled(true);
    }

    // Кастомные предметы нельзя тратить в обычном крафте
    @EventHandler
    public void onVanillaCraft(PrepareItemCraftEvent e) {
        for (ItemStack item : e.getInventory().getMatrix()) {
            if (configManager.getItemId(item) != null) {
                e.getInventory().setResult(null);
                return;
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onStorageClick(InventoryClickEvent e) {
        saveLater(e.getView().getTopInventory());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onStorageDrag(InventoryDragEvent e) {
        saveLater(e.getView().getTopInventory());
    }

    @EventHandler
    public void onStorageClose(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof com.milrp.MilRPItems.Storage st)) return;
        if (plugin.getOpenStorage().get(st.display.getUniqueId()) != st) return;
        plugin.saveStorage(st);
        if (e.getInventory().getViewers().size() <= 1) plugin.getOpenStorage().remove(st.display.getUniqueId());
    }

    private void saveLater(Inventory inv) {
        if (!(inv.getHolder() instanceof com.milrp.MilRPItems.Storage st)) return;
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (plugin.getOpenStorage().get(st.display.getUniqueId()) == st) plugin.saveStorage(st);
        });
    }
}
