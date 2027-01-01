package com.milrp.mechanics;

import com.milrp.MilRPItems;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Универсальный обработчик действий для предметов и мечей.
 */
public class ActionExecutor {
    private final MilRPItems plugin;
    
    // Паттерны для распознавания действий
    private static final Pattern SOUND_PATTERN = Pattern.compile("^\\[sound\\]\\s+(.+?)\\s+([\\d.]+)\\s+([\\d.]+)$");
    private static final Pattern EFFECT_PATTERN = Pattern.compile("^\\[effect\\]\\s+(.+?):(.+):(.+)$");
    private static final Pattern LAUNCH_PATTERN = Pattern.compile("^\\[launch\\]\\s+([\\d.]+)$");
    private static final Pattern PARTICLE_PATTERN = Pattern.compile("^\\[particle\\]\\s+(.+):(.+)$");
    private static final Pattern MESSAGE_PATTERN = Pattern.compile("^\\[message\\]\\s+(.*)$");
    private static final Pattern CONSOLE_PATTERN = Pattern.compile("^\\[console\\]\\s+(.*)$");
    
    public ActionExecutor(MilRPItems plugin) {
        this.plugin = plugin;
    }
    
    /**
     * Выполняет список действий для игрока.
     */
    public void executeActions(Player player, List<String> actions) {
        if (actions == null || actions.isEmpty()) return;
        
        for (String action : actions) {
            executeAction(player, action);
        }
    }
    
    /**
     * Выполняет одно действие для игрока.
     */
    public void executeAction(Player player, String action) {
        if (action == null || action.isEmpty()) return;
        
        // Выполняем в основном потоке
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            executeActionSync(player, action);
        });
    }
    
    /**
     * Синхронное выполнение действия.
     */
    private void executeActionSync(Player player, String action) {
        if (action.startsWith("[sound]")) {
            handleSound(player, action);
        } else if (action.startsWith("[effect]")) {
            handleEffect(player, action);
        } else if (action.startsWith("[launch]")) {
            handleLaunch(player, action);
        } else if (action.startsWith("[particle]")) {
            handleParticle(player, action);
        } else if (action.startsWith("[message]")) {
            handleMessage(player, action);
        } else if (action.startsWith("[console]")) {
            handleConsole(player, action);
        }
    }
    
    /**
     * Обработка [sound] <звук> <громкость> <тон>
     */
    private void handleSound(Player player, String action) {
        Matcher matcher = SOUND_PATTERN.matcher(action);
        if (matcher.find()) {
            String sound = matcher.group(1);
            float volume = Float.parseFloat(matcher.group(2));
            float pitch = Float.parseFloat(matcher.group(3));
            player.playSound(player.getLocation(), sound, volume, pitch);
        }
    }
    
    /**
     * Обработка [effect] <эффект>:<секунды>:<уровень>
     */
    private void handleEffect(Player player, String action) {
        Matcher matcher = EFFECT_PATTERN.matcher(action);
        if (matcher.find()) {
            String effectName = matcher.group(1);
            int duration = Integer.parseInt(matcher.group(2));
            int level = Integer.parseInt(matcher.group(3));
            
            try {
                PotionEffectType type = PotionEffectType.getByName(effectName.toUpperCase());
                if (type != null) {
                    player.addPotionEffect(new PotionEffect(type, duration * 20, level, false, false));
                }
            } catch (Exception e) {
                // Игнорируем ошибки
            }
        }
    }
    
    /**
     * Обработка [launch] <сила>
     */
    private void handleLaunch(Player player, String action) {
        Matcher matcher = LAUNCH_PATTERN.matcher(action);
        if (matcher.find()) {
            double force = Double.parseDouble(matcher.group(1));
            Location location = player.getLocation();
            player.setVelocity(location.getDirection().multiply(force));
        }
    }
    
    /**
     * Обработка [particle] <частица>:<количество>
     */
    private void handleParticle(Player player, String action) {
        Matcher matcher = PARTICLE_PATTERN.matcher(action);
        if (matcher.find()) {
            String particleName = matcher.group(1);
            int count = Integer.parseInt(matcher.group(2));
            
            // Для простоты используем ванильные частицы
            // В будущем можно добавить поддержку кастомных частиц
            player.spawnParticles(org.bukkit.Particle.valueOf(particleName.toUpperCase()), 
                player.getLocation().add(0, 1, 0), count);
        }
    }
    
    /**
     * Обработка [message] <текст>
     */
    private void handleMessage(Player player, String action) {
        Matcher matcher = MESSAGE_PATTERN.matcher(action);
        if (matcher.find()) {
            String message = matcher.group(1);
            Component component = LegacyComponentSerializer.legacyAmpersand().deserialize(message);
            player.sendMessage(component);
        }
    }
    
    /**
     * Обработка [console] <команда с %player%>
     */
    private void handleConsole(Player player, String action) {
        Matcher matcher = CONSOLE_PATTERN.matcher(action);
        if (matcher.find()) {
            String command = matcher.group(1).replace("%player%", player.getName());
            plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(), command);
        }
    }
}
