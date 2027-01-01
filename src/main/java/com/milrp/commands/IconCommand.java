package com.milrp.commands;

import com.milrp.MilRPItems;
import com.milrp.api.IconAPI;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Команда для управления иконками.
 */
public class IconCommand implements CommandExecutor, TabCompleter {
    private final MilRPItems plugin;
    private final IconAPI iconAPI;
    
    public IconCommand(MilRPItems plugin, IconAPI iconAPI) {
        this.plugin = plugin;
        this.iconAPI = iconAPI;
    }
    
    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(ChatColor.RED + "Эту команду может использовать только игрок!");
            return true;
        }
        
        if (!player.hasPermission("milrp.admin")) {
            player.sendMessage(ChatColor.RED + "У вас нет прав для использования этой команды!");
            return true;
        }
        
        if (args.length == 0) {
            sendHelp(player);
            return true;
        }
        
        String subCommand = args[0].toLowerCase();
        
        switch (subCommand) {
            case "reload":
                reloadIcons(player);
                break;
            case "list":
                listIcons(player);
                break;
            case "register":
                if (args.length < 2) {
                    player.sendMessage(ChatColor.RED + "Использование: /icon register <icon_id>");
                    return true;
                }
                registerIcon(player, args[1]);
                break;
            case "test":
                testIcon(player, args.length > 1 ? args[1] : "ammo_545");
                break;
            default:
                sendHelp(player);
                break;
        }
        
        return true;
    }
    
    private void sendHelp(Player player) {
        player.sendMessage(ChatColor.GOLD + "=== MilRP Icon Commands ===");
        player.sendMessage(ChatColor.YELLOW + "/icon reload - Перезагрузить иконки");
        player.sendMessage(ChatColor.YELLOW + "/icon list - Показать список иконок");
        player.sendMessage(ChatColor.YELLOW + "/icon register <icon_id> - Зарегистрировать новую иконку");
        player.sendMessage(ChatColor.YELLOW + "/icon test [icon_id] - Показать тестовое сообщение");
    }
    
    private void reloadIcons(Player player) {
        // Очищаем кэш
        iconAPI.clearCache();
        
        // Перерегистрируем иконки из конфига
        plugin.registerIconsFromConfig();
        
        player.sendMessage(ChatColor.GREEN + "Иконки успешно перезагружены!");
    }
    
    private void listIcons(Player player) {
        player.sendMessage(ChatColor.GOLD + "=== Зарегистрированные иконки ===");
        
        int count = 0;
        for (String iconId : iconAPI.getIconCache().keySet()) {
            String glyph = iconAPI.getIconGlyph(iconId);
            player.sendMessage(ChatColor.YELLOW + glyph + " " + iconId);
            count++;
            
            if (count % 10 == 0) {
                player.sendMessage(ChatColor.GRAY + "... (остальные иконки)");
                break;
            }
        }
        
        player.sendMessage(ChatColor.GOLD + "Всего иконок: " + count);
    }
    
    private void registerIcon(Player player, String iconId) {
        if (iconAPI.registerIcon(iconId, null)) {
            player.sendMessage(ChatColor.GREEN + "Иконка " + iconId + " успешно зарегистрирована!");
        } else {
            player.sendMessage(ChatColor.RED + "Ошибка при регистрации иконки " + iconId);
        }
    }
    
    private void testIcon(Player player, String iconId) {
        String glyph = iconAPI.getIconGlyph(iconId);
        if (glyph != null) {
            player.sendMessage(ChatColor.GOLD + "Тестовая иконка:");
            player.sendMessage(glyph + " " + ChatColor.YELLOW + "Это тестовое сообщение с иконкой!");
            player.sendMessage(ChatColor.GRAY + "Глиф: " + glyph);
        } else {
            player.sendMessage(ChatColor.RED + "Иконка " + iconId + " не найдена!");
        }
    }
    
    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> completions = new ArrayList<>();
        
        if (!(sender instanceof Player player)) {
            return completions;
        }
        
        if (!player.hasPermission("milrp.admin")) {
            return completions;
        }
        
        if (args.length == 1) {
            List<String> subCommands = List.of("reload", "list", "register", "test");
            String input = args[0].toLowerCase();
            for (String sub : subCommands) {
                if (sub.startsWith(input)) {
                    completions.add(sub);
                }
            }
        } else if (args.length == 2 && args[0].equalsIgnoreCase("register")) {
            // Подсказка ID иконок из конфига
            completions.addAll(plugin.getConfig().getConfigurationSection("items").getKeys(false));
            completions.addAll(plugin.getConfig().getConfigurationSection("weapons").getKeys(false));
            completions.addAll(plugin.getConfig().getConfigurationSection("melee").getKeys(false));
            completions.addAll(plugin.getConfig().getConfigurationSection("blocks").getKeys(false));
        }
        
        return completions;
    }
}
