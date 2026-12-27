package com.milrp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.util.*;

public class MilRPItems extends JavaPlugin implements Listener {

    private NamespacedKey idKey, typeKey, blockIdKey, craftKey;

    private static final class Menu implements InventoryHolder {
        private final String blockId;
        private Inventory inventory;
        private int page;
        private Menu(String blockId) { this.blockId = blockId; }
        @Override
        public @NotNull Inventory getInventory() { return inventory; }
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        idKey = new NamespacedKey(this, "item_id");
        typeKey = new NamespacedKey(this, "item_type");
        blockIdKey = new NamespacedKey(this, "block_id");
        craftKey = new NamespacedKey(this, "craft_key");
        getServer().getPluginManager().registerEvents(this, this);
        Objects.requireNonNull(getCommand("milrp")).setExecutor(this);
    }

    private Component color(String s) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(s == null ? "" : s);
    }

    private String data(ItemStack item, NamespacedKey key) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(key, PersistentDataType.STRING);
    }

    public ItemStack buildItem(String id, int amount) {
        String type;
        Material material;
        ConfigurationSection sec;
        if ((sec = getConfig().getConfigurationSection("items." + id)) != null) {
            type = sec.getString("type", "ITEM");
            material = Material.matchMaterial(sec.getString("material", "PAPER"));
        } else if ((sec = getConfig().getConfigurationSection("blocks." + id)) != null) {
            type = "BLOCK";
            material = Material.BARRIER;
        } else {
            return null;
        }
        if (material == null) return null;

        ItemStack item = new ItemStack(material, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(color(sec.getString("name", id)));
        String model = sec.getString("model");
        if (model != null) meta.setItemModel(NamespacedKey.fromString(model));
        meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, id);
        meta.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, type);
        item.setItemMeta(meta);
        return item;
    }

    /** API для других плагинов: ID кастомного предмета или null. */
    public String getItemId(ItemStack item) {
        return data(item, idKey);
    }

    private void give(Player p, ItemStack item) {
        if (item == null) return;
        p.getInventory().addItem(item).values()
                .forEach(rest -> p.getWorld().dropItemNaturally(p.getLocation(), rest));
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command cmd, @NotNull String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Команда только для игроков.");
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("menu")) {
            openCatalog(p, 0);
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            p.sendMessage(color("&aКонфиг перезагружен."));
            return true;
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("give")) {
            int amount = 1;
            if (args.length >= 3) {
                try {
                    amount = Math.max(1, Math.min(640, Integer.parseInt(args[2])));
                } catch (NumberFormatException ex) {
                    p.sendMessage(color("&cКоличество должно быть числом."));
                    return true;
                }
            }
            ItemStack item = buildItem(args[1], 1);
            if (item == null) {
                p.sendMessage(color("&cПредмет не найден в config.yml"));
                return true;
            }
            while (amount > 0) {
                int part = Math.min(amount, item.getMaxStackSize());
                give(p, buildItem(args[1], part));
                amount -= part;
            }
            p.sendMessage(color("&aВыдано: " + args[1]));
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("removeblock")) {
            for (Entity en : p.getNearbyEntities(3, 3, 3)) {
                String id = en.getPersistentDataContainer().get(blockIdKey, PersistentDataType.STRING);
                if (id != null && en instanceof Interaction base) breakFurniture(p, base, id);
            }
            p.sendMessage(color("&cБлоки рядом удалены."));
            return true;
        }
        p.sendMessage(color("&e/milrp menu | /milrp give <id> [кол-во] | /milrp removeblock | /milrp reload"));
        return true;
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        ItemStack hand = e.getItemInHand();
        String id = data(hand, idKey);
        if (!"BLOCK".equals(data(hand, typeKey)) || id == null) return;

        e.setCancelled(true);
        Player p = e.getPlayer();
        EquipmentSlot slot = e.getHand();
        if (!e.getBlockPlaced().getWorld().getNearbyEntities(e.getBlockPlaced().getBoundingBox().expand(-0.1),
                en -> en.getPersistentDataContainer().has(blockIdKey, PersistentDataType.STRING)).isEmpty()
                || !e.getBlockPlaced().getWorld().getNearbyEntities(e.getBlockPlaced().getLocation().add(0.5, 0.5, 0.5), 0.4, 0.4, 0.4,
                en -> en.getPersistentDataContainer().has(blockIdKey, PersistentDataType.STRING)).isEmpty()) return;
        Location loc = e.getBlockPlaced().getLocation().add(0.5, 0, 0.5);
        loc.setYaw(Math.round(p.getLocation().getYaw() / 90f) * 90f);

        // Отмена события возвращает предмет, поэтому списываем его на следующем тике
        getServer().getScheduler().runTask(this, () -> {
            ItemStack current = p.getInventory().getItem(slot);
            if (!id.equals(data(current, idKey))) return;
            byte[] original = current.asOne().serializeAsBytes();
            if (p.getGameMode() != GameMode.CREATIVE) current.setAmount(current.getAmount() - 1);

            loc.getWorld().spawn(loc.clone().add(0, 0.5, 0), ItemDisplay.class, d -> {
                d.setItemStack(buildItem(id, 1));
                d.getPersistentDataContainer().set(key("item"), PersistentDataType.BYTE_ARRAY, original);
                d.getPersistentDataContainer().set(blockIdKey, PersistentDataType.STRING, id);
            });
            loc.getWorld().spawn(loc, Interaction.class, i -> {
                i.setInteractionWidth(1.0f);
                i.setInteractionHeight(1.0f);
                i.getPersistentDataContainer().set(blockIdKey, PersistentDataType.STRING, id);
            });
        });
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityInteract(PlayerInteractEntityEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Player p = e.getPlayer();
        String blockId = e.getRightClicked().getPersistentDataContainer().get(blockIdKey, PersistentDataType.STRING);
        if (blockId != null) {
            e.setCancelled(true);
            openMenu(p, e.getRightClicked(), blockId);
            return;
        }
    }

    private void openCatalog(Player p, int page) {
        List<String> ids = new ArrayList<>();
        for (String section : List.of("items", "blocks")) {
            ConfigurationSection sec = getConfig().getConfigurationSection(section);
            if (sec != null) ids.addAll(sec.getKeys(false));
        }
        int pages = Math.max(1, (ids.size() + 44) / 45);
        Menu menu = new Menu(null);
        menu.page = Math.max(0, Math.min(page, pages - 1));
        Inventory inv = Bukkit.createInventory(menu, 54,
                color("&8Предметы MilRP " + (menu.page + 1) + "/" + pages));
        menu.inventory = inv;
        for (int i = 0; i < 45 && menu.page * 45 + i < ids.size(); i++) {
            inv.setItem(i, buildItem(ids.get(menu.page * 45 + i), 1));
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

    private static final class Storage implements InventoryHolder {
        private ItemDisplay display;
        private Inventory inventory;
        @Override
        public @NotNull Inventory getInventory() { return inventory; }
    }

    // одно общее окно на блок, чтобы два игрока не могли дублировать вещи
    private final Map<UUID, Storage> open = new HashMap<>();
    private final Map<String, Integer> hits = new HashMap<>();

    @Override
    public void onDisable() {
        for (Storage st : new ArrayList<>(open.values())) {
            save(st);
            new ArrayList<>(st.inventory.getViewers()).forEach(HumanEntity::closeInventory);
        }
        open.clear();
    }

    private NamespacedKey key(String name) {
        return new NamespacedKey(this, name);
    }

    private ItemDisplay displayOf(Entity base, String id) {
        for (Entity en : base.getNearbyEntities(0.3, 1, 0.3)) {
            if (en instanceof ItemDisplay d && id.equals(d.getPersistentDataContainer()
                    .get(blockIdKey, PersistentDataType.STRING))) return d;
        }
        return null;
    }

    private void openStorage(Player p, Entity base, String id, ConfigurationSection sec) {
        ItemDisplay display = displayOf(base, id);
        if (display == null) return;
        Storage st = open.get(display.getUniqueId());
        if (st == null) {
            st = new Storage();
            st.display = display;
            int rows = Math.max(1, Math.min(6, sec.getInt("rows", 3)));
            Component title = color(sec.getString("name"));
            String glyph = sec.getString("gui_glyph", "");
            if (!glyph.isEmpty()) {
                // \uF801 = сдвиг -8, \uF802 = сдвиг -169 (см. font/gui.json)
                title = Component.text()
                        .append(Component.text("\uF801" + glyph + "\uF802")
                                .font(net.kyori.adventure.key.Key.key("milrp", "gui"))
                                .color(net.kyori.adventure.text.format.NamedTextColor.WHITE))
                        .append(title).build();
            }
            st.inventory = Bukkit.createInventory(st, rows * 9, title);
            byte[] saved = display.getPersistentDataContainer().get(key("contents"), PersistentDataType.BYTE_ARRAY);
            if (saved != null) {
                ItemStack[] items = ItemStack.deserializeItemsFromBytes(saved);
                for (int i = 0; i < items.length; i++) {
                    if (items[i] == null || items[i].isEmpty()) continue;
                    if (i < st.inventory.getSize()) st.inventory.setItem(i, items[i]);
                    else display.getWorld().dropItemNaturally(display.getLocation(), items[i]);
                }
            }
            open.put(display.getUniqueId(), st);
        }
        p.openInventory(st.inventory);
    }

    private void save(Storage st) {
        st.display.getPersistentDataContainer().set(key("contents"), PersistentDataType.BYTE_ARRAY,
                ItemStack.serializeItemsAsBytes(st.inventory.getContents()));
    }

    private void saveLater(Inventory inv) {
        if (!(inv.getHolder() instanceof Storage st)) return;
        getServer().getScheduler().runTask(this, () -> {
            if (open.get(st.display.getUniqueId()) == st) save(st);
        });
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
        if (!(e.getInventory().getHolder() instanceof Storage st)) return;
        if (open.get(st.display.getUniqueId()) != st) return;
        save(st);
        if (e.getInventory().getViewers().size() <= 1) open.remove(st.display.getUniqueId());
    }

    @EventHandler
    public void onPunch(io.papermc.paper.event.player.PrePlayerAttackEntityEvent e) {
        if (!(e.getAttacked() instanceof Interaction base)) return;
        String id = base.getPersistentDataContainer().get(blockIdKey, PersistentDataType.STRING);
        if (id == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (p.getGameMode() == GameMode.ADVENTURE || p.getGameMode() == GameMode.SPECTATOR) return;

        String hitKey = p.getUniqueId() + ":" + base.getUniqueId();
        int count = hits.merge(hitKey, 1, Integer::sum);
        if (count == 1) getServer().getScheduler().runTaskLater(this, () -> hits.remove(hitKey), 60L);
        boolean creative = p.getGameMode() == GameMode.CREATIVE;
        if (!creative && count < getConfig().getInt("blocks." + id + ".hits", 3)) {
            p.playSound(base.getLocation(), Sound.BLOCK_WOOD_HIT, 1f, 1f);
            return;
        }
        hits.remove(hitKey);
        breakFurniture(p, base, id);
    }

    private void breakFurniture(Player p, Interaction base, String id) {
        // чтобы плагины защиты территорий могли запретить ломание
        var check = new org.bukkit.event.block.BlockBreakEvent(base.getLocation().getBlock(), p);
        check.setDropItems(false);
        if (!check.callEvent() || !base.isValid()) return;

        Location drop = base.getLocation().add(0, 0.3, 0);
        ItemStack item = buildItem(id, 1);
        ItemDisplay display = displayOf(base, id);
        if (display != null) {
            Storage st = open.remove(display.getUniqueId());
            if (st != null) {
                save(st);
                new ArrayList<>(st.inventory.getViewers()).forEach(HumanEntity::closeInventory);
            }
            var pdc = display.getPersistentDataContainer();
            byte[] contents = pdc.get(key("contents"), PersistentDataType.BYTE_ARRAY);
            if (contents != null) {
                for (ItemStack content : ItemStack.deserializeItemsFromBytes(contents)) {
                    if (content != null && !content.isEmpty()) drop.getWorld().dropItemNaturally(drop, content);
                }
            }
            byte[] original = pdc.get(key("item"), PersistentDataType.BYTE_ARRAY);
            if (original != null) item = ItemStack.deserializeBytes(original);
            display.remove();
        }
        base.remove();
        if (p.getGameMode() != GameMode.CREATIVE && item != null) drop.getWorld().dropItemNaturally(drop, item);
        drop.getWorld().playSound(drop, Sound.BLOCK_WOOD_BREAK, 1f, 1f);
    }

    private void openMenu(Player p, Entity base, String blockId) {
        ConfigurationSection sec = getConfig().getConfigurationSection("blocks." + blockId);
        if (sec == null) return;
        if ("STORAGE".equals(sec.getString("action"))) {
            openStorage(p, base, blockId, sec);
            return;
        }
        Menu menu = new Menu(blockId);
        Inventory inv = Bukkit.createInventory(menu, 9, color(sec.getString("name")));
        menu.inventory = inv;

        if ("MENU".equals(sec.getString("action", "MENU"))) {
            List<String> list = sec.getStringList("menu_items");
            for (int i = 0; i < Math.min(list.size(), 9); i++) {
                inv.setItem(i, buildItem(list.get(i), 1));
            }
        } else {
            ConfigurationSection crafts = sec.getConfigurationSection("crafts");
            if (crafts != null) {
                int slot = 0;
                for (String key : crafts.getKeys(false)) {
                    ConfigurationSection c = crafts.getConfigurationSection(key);
                    if (c == null || slot >= 9) continue;
                    ItemStack icon = buildItem(c.getString("result"), c.getInt("result_amount", 1));
                    if (icon == null) continue;
                    ItemMeta m = icon.getItemMeta();
                    m.lore(List.of(color("&7Требуется: &f" + c.getString("cost_item") + " x" + c.getInt("cost_amount", 1))));
                    m.getPersistentDataContainer().set(craftKey, PersistentDataType.STRING, key);
                    icon.setItemMeta(m);
                    inv.setItem(slot++, icon);
                }
            }
        }
        p.openInventory(inv);
    }

    @EventHandler
    public void onGuiClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menu menu)) return;
        e.setCancelled(true); // в нашем меню нельзя ничего перекладывать
        if (e.getClickedInventory() != e.getView().getTopInventory()) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;
        ItemStack clicked = e.getCurrentItem();
        if (menu.blockId == null) {
            int slot = e.getSlot();
            if ((slot == 45 || slot == 53) && clicked != null) {
                int next = menu.page + (slot == 45 ? -1 : 1);
                getServer().getScheduler().runTask(this, () -> openCatalog(p, next));
                return;
            }
            String id = data(clicked, idKey);
            if (id != null) give(p, buildItem(id, e.isShiftClick() ? clicked.getMaxStackSize() : 1));
            return;
        }
        String itemId = data(clicked, idKey);
        if (itemId == null) return;

        String craft = data(clicked, craftKey);
        if (craft == null) {
            give(p, buildItem(itemId, 1));
            getServer().getScheduler().runTask(this, () -> p.closeInventory());
            return;
        }
        ConfigurationSection c = getConfig().getConfigurationSection("blocks." + menu.blockId + ".crafts." + craft);
        if (c == null) return;
        ItemStack result = buildItem(c.getString("result"), c.getInt("result_amount", 1));
        if (result == null) return;
        if (consume(p, c.getString("cost_item"), c.getInt("cost_amount", 1))) {
            give(p, result);
            p.playSound(p.getLocation(), Sound.BLOCK_ANVIL_USE, 1f, 1.2f);
        } else {
            p.sendMessage(color("&cНедостаточно ресурсов!"));
        }
    }

    @EventHandler
    public void onGuiDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menu) e.setCancelled(true);
    }

    // Кастомные предметы нельзя тратить в обычном крафте
    @EventHandler
    public void onVanillaCraft(PrepareItemCraftEvent e) {
        for (ItemStack item : e.getInventory().getMatrix()) {
            if (data(item, idKey) != null) {
                e.getInventory().setResult(null);
                return;
            }
        }
    }

    private boolean consume(Player p, String id, int amount) {
        if (id == null) return false;
        ItemStack[] contents = p.getInventory().getStorageContents();
        int found = 0;
        for (ItemStack item : contents) {
            if (id.equals(data(item, idKey))) found += item.getAmount();
        }
        if (found < amount) return false;
        for (ItemStack item : contents) {
            if (amount <= 0) break;
            if (!id.equals(data(item, idKey))) continue;
            int take = Math.min(amount, item.getAmount());
            item.setAmount(item.getAmount() - take);
            amount -= take;
        }
        return true;
    }

    private final Map<String, Long> useCooldowns = new HashMap<>();
    private final Set<UUID> pending = new HashSet<>();

    // Функции предмета берутся из раздела items.<id>.use по внутреннему ID, название не важно
    @EventHandler
    public void onUse(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (!e.getAction().isRightClick()) return;
        ItemStack item = e.getItem();
        String id = data(item, idKey);
        if (id == null) return;
        ConfigurationSection use = getConfig().getConfigurationSection("items." + id + ".use");
        if (use == null) return;
        e.setCancelled(true);
        Player p = e.getPlayer();

        String key = p.getUniqueId() + ":" + id;
        long now = System.currentTimeMillis();
        long left = useCooldowns.getOrDefault(key, 0L) - now;
        if (left > 0) {
            p.sendActionBar(color("&cПерезарядка: " + (left + 999) / 1000 + " с"));
            return;
        }
        if (pending.contains(p.getUniqueId())) return;

        int delay = use.getInt("delay", 0);
        if (delay <= 0) {
            activate(p, item, id, use);
            return;
        }
        pending.add(p.getUniqueId());
        int slot = p.getInventory().getHeldItemSlot();
        int[] seconds = {delay};
        getServer().getScheduler().runTaskTimer(this, task -> {
            ItemStack held = p.getInventory().getItemInMainHand();
            if (!p.isOnline() || p.isDead() || p.getInventory().getHeldItemSlot() != slot
                    || !id.equals(data(held, idKey))) {
                p.sendActionBar(color("&cДействие прервано"));
            } else if (seconds[0] > 0) {
                p.sendActionBar(color("&eПрименение: " + seconds[0]-- + " с"));
                return;
            } else {
                activate(p, held, id, use);
                p.sendActionBar(color("&aГотово"));
            }
            pending.remove(p.getUniqueId());
            task.cancel();
        }, 0L, 20L);
    }

    private void activate(Player p, ItemStack item, String id, ConfigurationSection use) {
        double cooldown = use.getDouble("cooldown", 1);
        useCooldowns.put(p.getUniqueId() + ":" + id, System.currentTimeMillis() + (long) (cooldown * 1000));
        if (cooldown > 0) {
            // своя группа перезарядки, чтобы не затрагивать другие предметы из того же материала
            ItemMeta meta = item.getItemMeta();
            var component = meta.getUseCooldown();
            component.setCooldownGroup(new NamespacedKey(this, id));
            component.setCooldownSeconds((float) cooldown);
            meta.setUseCooldown(component);
            item.setItemMeta(meta);
            p.setCooldown(item, (int) (cooldown * 20));
        }

        // Формат эффекта: название:секунды:уровень
        for (String line : use.getStringList("effects")) {
            try {
                String[] part = line.split(":");
                var effect = io.papermc.paper.registry.RegistryAccess.registryAccess()
                        .getRegistry(io.papermc.paper.registry.RegistryKey.MOB_EFFECT)
                        .get(NamespacedKey.minecraft(part[0]));
                if (effect == null) throw new IllegalArgumentException();
                p.addPotionEffect(new org.bukkit.potion.PotionEffect(effect,
                        Integer.parseInt(part[1]) * 20, Integer.parseInt(part[2]) - 1));
            } catch (RuntimeException ex) {
                getLogger().warning("Неверный эффект у " + id + ": " + line);
            }
        }
        String sound = use.getString("sound");
        if (sound != null) p.getWorld().playSound(p.getLocation(), sound, 1f, 1f);
        String particle = use.getString("particle");
        if (particle != null) {
            try {
                p.getWorld().spawnParticle(Particle.valueOf(particle), p.getLocation().add(0, 1, 0), 20, 0.4, 0.5, 0.4);
            } catch (IllegalArgumentException ex) {
                getLogger().warning("Неверная частица у " + id + ": " + particle);
            }
        }
        double launch = use.getDouble("launch", 0);
        if (launch != 0) p.setVelocity(p.getLocation().getDirection().multiply(launch));
        if (use.getBoolean("consume", false)) item.setAmount(item.getAmount() - 1);
    }

    @EventHandler
    public void onBookEdit(PlayerEditBookEvent e) {
        BookMeta old = e.getPreviousBookMeta();
        String id = old.getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
        if (id == null) return;
        BookMeta updated = e.getNewBookMeta();
        updated.displayName(old.displayName());
        updated.setItemModel(old.getItemModel());
        updated.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, id);
        updated.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, "BOOK");
        e.setNewBookMeta(updated);
    }
}
