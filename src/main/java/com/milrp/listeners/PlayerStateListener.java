package com.milrp.listeners;

import com.milrp.MilRPItems;
import com.milrp.managers.ConfigManager;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerEditBookEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.UUID;

/**
 * Слушатель состояния игрока: выход, смерть, книга, ограничения во время перезарядки.
 */
public class PlayerStateListener implements Listener {

    private final MilRPItems plugin;
    private final ConfigManager configManager;

    public PlayerStateListener(MilRPItems plugin) {
        this.plugin = plugin;
        this.configManager = plugin.getConfigManager();
    }

    @EventHandler
    public void onBookEdit(PlayerEditBookEvent e) {
        BookMeta old = e.getPreviousBookMeta();
        String id = old.getPersistentDataContainer().get(new NamespacedKey(plugin, "item_id"), PersistentDataType.STRING);
        if (id == null) return;
        BookMeta updated = e.getNewBookMeta();
        updated.displayName(old.displayName());
        updated.setItemModel(old.getItemModel());
        updated.getPersistentDataContainer().set(new NamespacedKey(plugin, "item_id"), PersistentDataType.STRING, id);
        updated.getPersistentDataContainer().set(new NamespacedKey(plugin, "item_type"), PersistentDataType.STRING, "BOOK");
        e.setNewBookMeta(updated);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        UUID uuid = p.getUniqueId();
        plugin.cancelReload(p, false);
        if (plugin.getGunListener() != null) plugin.getGunListener().clearPlayer(uuid);
        plugin.getPending().remove(uuid);
        for (ItemStack it : p.getInventory().getContents()) plugin.setAimModel(it, false);
        String prefix = uuid + ":";
        plugin.getUseCooldowns().keySet().removeIf(k -> k.startsWith(prefix));
        long now = System.currentTimeMillis();
        plugin.getUseCooldowns().values().removeIf(end -> end <= now);
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent e) {
        ItemStack dropped = e.getItemDrop().getItemStack();
        plugin.setAimModel(dropped, false);
        e.getItemDrop().setItemStack(dropped);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onReloadClick(InventoryClickEvent e) {
        UUID uuid = e.getWhoClicked().getUniqueId();
        if (!plugin.getReloads().containsKey(uuid)) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() == null) return;
        if (!e.getClickedInventory().equals(p.getInventory())) return;
        int held = p.getInventory().getHeldItemSlot();
        // Слот в нажатом инвентаре (getSlot уже переведён из raw-слота представления)
        int slot = e.getSlot();
        boolean touchingHeld = slot == held
                || (slot >= 0 && slot < p.getInventory().getSize()
                    && configManager.getGunByStack(e.getClickedInventory().getItem(slot)) != null);
        if (touchingHeld) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onReloadDrag(InventoryDragEvent e) {
        UUID uuid = e.getWhoClicked().getUniqueId();
        if (!plugin.getReloads().containsKey(uuid)) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;
        int held = p.getInventory().getHeldItemSlot();
        // raw-слот слота игрока в представлении = размер верхнего инвентаря + индекс слота
        int raw = held + e.getView().getTopInventory().getSize();
        if (e.getRawSlots().contains(raw) && configManager.getGunByStack(p.getInventory().getItem(held)) != null) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onGunnerDeath(PlayerDeathEvent e) {
        plugin.cancelReload(e.getPlayer(), false);
        if (plugin.getGunListener() != null) plugin.getGunListener().clearPlayer(e.getPlayer().getUniqueId());
        e.getDrops().forEach(it -> plugin.setAimModel(it, false));
        for (ItemStack it : e.getPlayer().getInventory().getContents()) plugin.setAimModel(it, false);
    }
}
