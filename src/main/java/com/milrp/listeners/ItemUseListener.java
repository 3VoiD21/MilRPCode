package com.milrp.listeners;

import com.milrp.MilRPItems;
import com.milrp.managers.ConfigManager;
import com.milrp.mechanics.ActionExecutor;
import net.kyori.adventure.text.Component;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * Слушатель для использования предметов и холодного оружия.
 */
public class ItemUseListener implements Listener {
    private final MilRPItems plugin;
    private final ConfigManager configManager;
    private final ActionExecutor actionExecutor;
    
    public ItemUseListener(MilRPItems plugin, ConfigManager configManager, ActionExecutor actionExecutor) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.actionExecutor = actionExecutor;
    }
    
    /**
     * Обработка правого клика по предмету (использование).
     */
    @EventHandler
    public void onItemUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        
        Player player = event.getPlayer();
        ItemStack item = event.getItem();
        
        if (item == null || item.isEmpty()) return;
        
        String itemId = configManager.getItemId(item);
        if (itemId == null) return;
        
        // Получаем настройки предмета
        String itemType = configManager.getItemType(item);
        
        // Расходники
        if ("ITEM".equals(itemType)) {
            handleItemUse(player, item, itemId);
        }
    }
    
    /**
     * Обработка использования расходника.
     */
    private void handleItemUse(Player player, ItemStack item, String itemId) {
        // Проверяем кулдаун
        if (!checkCooldown(player, itemId)) return;
        
        // Получаем настройки предмета
        org.bukkit.configuration.ConfigurationSection itemConfig = 
            plugin.getConfig().getConfigurationSection("items." + itemId);
        
        if (itemConfig == null) return;
        
        // Выполняем действия
        List<String> actions = itemConfig.getStringList("use.actions");
        if (!actions.isEmpty()) {
            actionExecutor.executeActions(player, actions);
        }
        
        // Снижаем стак
        if (player.getGameMode() != GameMode.CREATIVE) {
            item.setAmount(item.getAmount() - 1);
        }
        
        // Устанавливаем кулдаун
        updateCooldown(player, itemId);
    }
    
    /**
     * Проверяет кулдаун предмета.
     */
    private boolean checkCooldown(Player player, String itemId) {
        Map<String, Long> cooldowns = plugin.getUseCooldowns();
        Long cooldownEnd = cooldowns.get(player.getUniqueId() + "_" + itemId);
        
        if (cooldownEnd != null && System.currentTimeMillis() < cooldownEnd) {
            long remaining = (cooldownEnd - System.currentTimeMillis()) / 1000;
            player.sendMessage(Component.text("&cПодождите " + remaining + " сек. before use!"));
            return false;
        }
        
        return true;
    }
    
    /**
     * Обновляет кулдаун предмета.
     */
    private void updateCooldown(Player player, String itemId) {
        org.bukkit.configuration.ConfigurationSection itemConfig = 
            plugin.getConfig().getConfigurationSection("items." + itemId);
        
        if (itemConfig == null) return;
        
        int delay = itemConfig.getInt("delay", 0);
        if (delay > 0) {
            plugin.getUseCooldowns().put(player.getUniqueId() + "_" + itemId, 
                System.currentTimeMillis() + delay * 1000);
        }
    }
    
    /**
     * Защита от дюпа при перезарядке.
     */
    @EventHandler
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        
        // Если игрок перезаряжает оружие, запрещаем выбрасывать
        if (plugin.getReloads().containsKey(uuid)) {
            // Проверяем, выбрасываем ли оружие
            ItemStack item = event.getItemDrop().getItemStack();
            if (configManager.getGunByStack(item) != null) {
                event.setCancelled(true);
                player.sendMessage(Component.text("&cНельзя выбрасывать оружие во время перезарядки!"));
            }
        }
    }
    
    /**
     * Защита от перемещения оружия во время перезарядки.
     */
    @EventHandler
    public void onPlayerSwapHandItems(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        
        if (plugin.getReloads().containsKey(player.getUniqueId())) {
            event.setCancelled(true);
            player.sendMessage(Component.text("&cНельзя менять руку во время перезарядки!"));
        }
    }
}
