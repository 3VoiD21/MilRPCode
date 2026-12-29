package com.milrp.commands;

import com.milrp.MilRPItems;
import com.milrp.managers.ConfigManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class MilRPCommand implements org.bukkit.command.CommandExecutor, org.bukkit.command.TabCompleter {

    private final MilRPItems plugin;
    private final ConfigManager configManager;

    public MilRPCommand(MilRPItems plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
    }

    public Component color(String s) {
        return configManager.color(s);
    }

    @Override
    public boolean onCommand(org.bukkit.command.CommandSender sender, org.bukkit.command.Command command, String label, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            configManager.reload();
            sender.sendMessage(Component.text("Конфиг перезагружен."));
            return true;
        }

        if (!(sender instanceof Player p)) {
            sender.sendMessage(Component.text("Команда только для игроков."));
            return true;
        }

        if (args.length == 0 || args[0].equalsIgnoreCase("menu")) {
            plugin.openCatalog(p, 0);
            return true;
        }

        if (args.length >= 2 && args[0].equalsIgnoreCase("give")) {
            int amount = 1;
            if (args.length >= 3) {
                try {
                    amount = Math.max(1, Math.min(640, Integer.parseInt(args[2])));
                } catch (NumberFormatException ex) {
                    p.sendMessage(Component.text("Количество должно быть числом."));
                    return true;
                }
            }
            ItemStack item = configManager.buildItem(args[1], 1);
            if (item == null) {
                p.sendMessage(Component.text("Предмет не найден в config.yml"));
                return true;
            }
            boolean stackable = item.getMaxStackSize() > 1;
            while (amount > 0) {
                int part = stackable ? Math.min(amount, item.getMaxStackSize()) : 1;
                give(p, configManager.buildItem(args[1], part));
                amount -= part;
            }
            p.sendMessage(Component.text("Выдано: " + args[1]));
            return true;
        }

        if (args.length == 1 && args[0].equalsIgnoreCase("reissue")) {
            // Перевыдача предметов MilRP по актуальному шаблону (лечит старые патроны и т.п.)
            int replaced = 0;
            ItemStack[] contents = p.getInventory().getStorageContents();
            for (int i = 0; i < contents.length; i++) {
                ItemStack old = contents[i];
                if (old == null || old.isEmpty()) continue;
                ItemStack fresh = configManager.reissue(old);
                if (fresh == null) continue;
                contents[i] = fresh;
                replaced++;
            }
            p.getInventory().setStorageContents(contents);
            p.sendMessage(Component.text("Перевыдано предметов: " + replaced));
            return true;
        }

        if (args.length == 1 && args[0].equalsIgnoreCase("removeblock")) {
            for (Entity en : p.getNearbyEntities(3, 3, 3)) {
                String id = en.getPersistentDataContainer().get(
                        new org.bukkit.NamespacedKey(plugin, "block_id"), org.bukkit.persistence.PersistentDataType.STRING);
                if (id != null && en instanceof ItemDisplay display) {
                    plugin.breakFurniture(p, display, id);
                }
            }
            p.sendMessage(Component.text("Блоки рядом удалены."));
            return true;
        }

        p.sendMessage(Component.text("/milrp menu | /milrp give <id> [кол-во] | /milrp reissue | /milrp removeblock | /milrp reload"));
        return true;
    }

    private void give(Player p, ItemStack item) {
        if (item == null) return;
        p.getInventory().addItem(item).values()
                .forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
    }

    @Override
    public List<String> onTabComplete(org.bukkit.command.CommandSender sender, org.bukkit.command.Command command, String label, String[] args) {
        List<String> options = new ArrayList<>();
        if (args.length == 1) {
            options.addAll(Arrays.asList("menu", "give", "reissue", "removeblock", "reload"));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("give")) {
            // Загружаем ID из кэша вместо конфига
            for (String id : configManager.getItemsCache().keySet()) {
                options.add(id);
            }
            for (String id : configManager.getWeaponsCache().keySet()) {
                options.add(id);
            }
            for (String id : configManager.getMeleeCache().keySet()) {
                options.add(id);
            }
            for (String id : configManager.getBlocksCache().keySet()) {
                options.add(id);
            }
        }
        String typed = args[args.length - 1].toLowerCase();
        return options.stream().filter(o -> o.toLowerCase().startsWith(typed)).toList();
    }
}
