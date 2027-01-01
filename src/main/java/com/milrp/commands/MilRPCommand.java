package com.milrp.commands;

import com.milrp.MilRPItems;
import com.milrp.api.IconAPI;
import com.milrp.data.GunData;
import com.milrp.furniture.FurnitureManager;
import com.milrp.managers.ConfigManager;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class MilRPCommand implements org.bukkit.command.CommandExecutor, org.bukkit.command.TabCompleter {

    private final MilRPItems plugin;
    private final ConfigManager configManager;
    private IconAPI iconAPI;

    public MilRPCommand(MilRPItems plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
    }
    
    public void setIconAPI(IconAPI iconAPI) {
        this.iconAPI = iconAPI;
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
        
        // Подкоманда /milrp icon
        if (args.length >= 1 && args[0].equalsIgnoreCase("icon")) {
            return handleIconCommand(sender, args);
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

        if (args.length == 1 && args[0].equalsIgnoreCase("removeinteraction")) {
            // Удаление Interaction-сущностей мебели в радиусе 3 блоков
            FurnitureManager furnitureManager = plugin.getFurnitureManager();
            int removed = 0;
            for (Entity en : p.getNearbyEntities(3, 3, 3)) {
                if (en instanceof Interaction interaction && plugin.isFurniture(en)) {
                    furnitureManager.removeFurniture(interaction);
                    removed++;
                }
            }
            p.sendMessage(Component.text("Удалено Interaction-сущностей: " + removed));
            return true;
        }

        if (args.length >= 3 && args[0].equalsIgnoreCase("setweapon")) {
            String weaponId = args[1];
            String param = args[2].toLowerCase();
            String value = args.length >= 4 ? args[3] : "";
            
            if (!configManager.containsGun(weaponId)) {
                p.sendMessage(Component.text("&cОружие не найдено: " + weaponId));
                return true;
            }
            
            GunData gun = configManager.getGun(weaponId);
            
            try {
                switch (param) {
                    case "damage" -> {
                        double val = Double.parseDouble(value);
                        gun.setDamage(val);
                        p.sendMessage(Component.text("&aУрон изменён на: " + val));
                    }
                    case "speed" -> {
                        double val = Double.parseDouble(value);
                        gun.setBulletSpeed(val);
                        p.sendMessage(Component.text("&aСкорость снарядов изменена на: " + val));
                    }
                    case "spread" -> {
                        double val = Double.parseDouble(value);
                        gun.setSpread(val);
                        p.sendMessage(Component.text("&aРазброс изменён на: " + val));
                    }
                    case "aimspread" -> {
                        double val = Double.parseDouble(value);
                        gun.setAimSpread(val);
                        p.sendMessage(Component.text("&aРазброс при прицеливании изменён на: " + val));
                    }
                    case "recoil" -> {
                        double val = Double.parseDouble(value);
                        gun.setRecoil(val);
                        p.sendMessage(Component.text("&aОтдача изменена на: " + val));
                    }
                    case "firerate" -> {
                        int val = Integer.parseInt(value);
                        gun.setFireRate(val);
                        p.sendMessage(Component.text("&aСкорострельность изменена на: " + val));
                    }
                    case "magsize" -> {
                        int val = Integer.parseInt(value);
                        gun.setMagSize(val);
                        p.sendMessage(Component.text("&aВместимость магазина изменена на: " + val));
                    }
                    case "reloadtime" -> {
                        double val = Double.parseDouble(value);
                        gun.setReloadTime(val);
                        p.sendMessage(Component.text("&aВремя перезарядки изменено на: " + val + " сек"));
                    }
                    case "range" -> {
                        double val = Double.parseDouble(value);
                        gun.setRange(val);
                        p.sendMessage(Component.text("&aДальность изменена на: " + val + " блоков"));
                    }
                    case "headshot" -> {
                        double val = Double.parseDouble(value);
                        gun.setHeadshotMultiplier(val);
                        p.sendMessage(Component.text("&aМножитель хедшота изменён на: " + val));
                    }
                    case "zoom" -> {
                        int val = Integer.parseInt(value);
                        gun.setZoomLevel(val);
                        p.sendMessage(Component.text("&aУровень зума изменён на: " + val));
                    }
                    case "gravity" -> {
                        boolean val = Boolean.parseBoolean(value);
                        gun.setGravity(val);
                        p.sendMessage(Component.text("&aГравитация снарядов изменена на: " + val));
                    }
                    case "sound" -> {
                        gun.setShootSound(value);
                        p.sendMessage(Component.text("&aЗвук выстрока изменён на: " + value));
                    }
                    default -> {
                        p.sendMessage(Component.text("&cНеизвестный параметр: " + param));
                        p.sendMessage(Component.text("&7Доступные: damage, speed, spread, aimspeed, recoil, firerate, magsize, reloadtime, range, headshot, zoom, gravity, sound"));
                        return true;
                    }
                }
                
                // Обновляем отображение оружия у игроков
                plugin.updateAllGuns();
                p.sendMessage(Component.text("&aОружие " + weaponId + " обновлено!"));
                return true;
                
            } catch (NumberFormatException ex) {
                p.sendMessage(Component.text("&cНеверное значение: " + value));
                return true;
            }
        }
        
        if (args.length == 2 && args[0].equalsIgnoreCase("getweapon")) {
            String weaponId = args[1];
            
            if (!configManager.containsGun(weaponId)) {
                p.sendMessage(Component.text("&cОружие не найдено: " + weaponId));
                return true;
            }
            
            GunData gun = configManager.getGun(weaponId);
            p.sendMessage(Component.text("&8=== &6" + gun.name() + " &8==="));
            p.sendMessage(Component.text("&7Урон: &f" + gun.damage()));
            p.sendMessage(Component.text("&7Скорость: &f" + gun.bulletSpeed()));
            p.sendMessage(Component.text("&7Разброс: &f" + gun.spread()));
            p.sendMessage(Component.text("&7Разброс прицел: &f" + gun.aimSpread()));
            p.sendMessage(Component.text("&7Отдача: &f" + gun.recoil()));
            p.sendMessage(Component.text("&7Скорострельность: &f" + gun.fireRate()));
            p.sendMessage(Component.text("&7Магазин: &f" + gun.magSize()));
            p.sendMessage(Component.text("&7Перезарядка: &f" + gun.reloadTime() + " сек"));
            p.sendMessage(Component.text("&7Дальность: &f" + gun.range() + " блоков"));
            p.sendMessage(Component.text("&7Хедшот: &f" + gun.headshotMultiplier() + "x"));
            p.sendMessage(Component.text("&7Зум: &f" + gun.zoomLevel()));
            p.sendMessage(Component.text("&7Гравитация: &f" + gun.gravity()));
            p.sendMessage(Component.text("&7Звук: &f" + gun.shootSound()));
            
            return true;
        }

        p.sendMessage(Component.text("/milrp menu | /milrp give <id> [кол-во] | /milrp reissue | /milrp removeblock | /milrp removeinteraction | /milrp reload | /milrp setweapon <id> <param> <value> | /milrp getweapon <id> | /milrp icon <subcommand>"));
        return true;
    }
    
    private boolean handleIconCommand(org.bukkit.command.CommandSender sender, String[] args) {
        if (args.length == 1) {
            sendIconHelp(sender);
            return true;
        }
        
        String subCommand = args[1].toLowerCase();
        
        switch (subCommand) {
            case "reload":
                if (iconAPI != null) {
                    iconAPI.clearCache();
                    sender.sendMessage(Component.text("Иконки перезагружены!"));
                    return true;
                }
                sender.sendMessage(Component.text("Иконка API не найдена!"));
                return true;
            case "list":
                if (iconAPI != null) {
                    sender.sendMessage(Component.text("=== Зарегистрированные иконки ==="));
                    iconAPI.getIconCache().forEach((iconId, glyph) -> 
                        sender.sendMessage(Component.text(glyph + " " + iconId)));
                    return true;
                }
                sender.sendMessage(Component.text("Иконка API не найдена!"));
                return true;
            default:
                sendIconHelp(sender);
                return true;
        }
    }
    
    private void sendIconHelp(org.bukkit.command.CommandSender sender) {
        sender.sendMessage(Component.text("&7=== MilRP Icon Commands ===&7"));
        sender.sendMessage(Component.text("&e/milrp icon reload - Перезагрузить иконки"));
        sender.sendMessage(Component.text("&e/milrp icon list - Показать список иконок"));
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
            options.addAll(Arrays.asList("menu", "give", "reissue", "removeblock", "removeinteraction", "reload", "setweapon", "getweapon", "icon"));
        } else if (args.length == 2) {
            if (args[0].equalsIgnoreCase("give")) {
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
            } else if (args[0].equalsIgnoreCase("setweapon") || args[0].equalsIgnoreCase("getweapon")) {
                for (String id : configManager.getWeaponsCache().keySet()) {
                    options.add(id);
                }
            } else if (args[0].equalsIgnoreCase("icon")) {
                options.addAll(Arrays.asList("reload", "list"));
            }
        } else if (args.length == 3 && args[0].equalsIgnoreCase("setweapon")) {
            List<String> params = Arrays.asList("damage", "speed", "spread", "aimspread", "recoil", "firerate", 
                    "magsize", "reloadtime", "range", "headshot", "zoom", "gravity", "sound");
            options.addAll(params);
        }
        
        String typed = args[args.length - 1].toLowerCase();
        return options.stream().filter(o -> o.toLowerCase().startsWith(typed)).toList();
    }
}
