package com.milrp.mechanics;

import com.milrp.MilRPItems;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

import java.util.List;

public class ActionExecutor {

    private final MilRPItems plugin;

    public ActionExecutor(MilRPItems plugin) {
        this.plugin = plugin;
    }

    public void executeActions(Player player, List<String> actions) {
        if (actions == null || actions.isEmpty()) return;

        for (String action : actions) {
            executeAction(player, action);
        }
    }

    public void executeAction(Player player, String action) {
        if (action == null || action.isEmpty()) return;

        String trimmed = action.trim();

        // [sound] <звук> <громкость> <тон>
        if (trimmed.startsWith("[sound]")) {
            parseSound(player, trimmed.substring(7).trim());
        }
        // [effect] <эффект>:<секунды>:<уровень>
        else if (trimmed.startsWith("[effect]")) {
            parseEffect(player, trimmed.substring(8).trim());
        }
        // [launch] <сила>
        else if (trimmed.startsWith("[launch]")) {
            parseLaunch(player, trimmed.substring(8).trim());
        }
        // [particle] <частица> <количество>
        else if (trimmed.startsWith("[particle]")) {
            parseParticle(player, trimmed.substring(10).trim());
        }
        // [message] <текст>
        else if (trimmed.startsWith("[message]")) {
            parseMessage(player, trimmed.substring(9).trim());
        }
        // [console] <команда с %player%>
        else if (trimmed.startsWith("[console]")) {
            parseConsole(player, trimmed.substring(9).trim());
        }
    }

    private void parseSound(Player player, String args) {
        String[] parts = args.split("\\s+");
        if (parts.length < 1) return;

        String sound = parts[0];
        float volume = parts.length > 1 ? Float.parseFloat(parts[1]) : 1.0f;
        float pitch = parts.length > 2 ? Float.parseFloat(parts[2]) : 1.0f;

        player.playSound(player.getLocation(), sound, volume, pitch);
    }

    private void parseEffect(Player player, String args) {
        String[] parts = args.split(":");
        if (parts.length < 3) return;

        try {
            PotionEffectType effect = PotionEffectType.getByName(parts[0].toUpperCase());
            if (effect == null) return;

            int duration = Integer.parseInt(parts[1]) * 20;
            int amplifier = Integer.parseInt(parts[2]) - 1;

            player.addPotionEffect(new PotionEffect(effect, duration, amplifier));
        } catch (NumberFormatException ignored) {
        }
    }

    private void parseLaunch(Player player, String args) {
        try {
            double strength = Double.parseDouble(args);
            Location eye = player.getEyeLocation();
            Vector dir = eye.getDirection().normalize().multiply(strength);
            player.setVelocity(player.getVelocity().add(dir));
        } catch (NumberFormatException ignored) {
        }
    }

    private void parseParticle(Player player, String args) {
        String[] parts = args.split("\\s+");
        if (parts.length < 2) return;

        try {
            Particle particle = Particle.valueOf(parts[0].toUpperCase());
            int count = Integer.parseInt(parts[1]);
            Location loc = player.getLocation().add(0, 1, 0);
            player.getWorld().spawnParticle(particle, loc, count, 0.4, 0.5, 0.4);
        } catch (IllegalArgumentException ignored) {
        }
    }

    private void parseMessage(Player player, String args) {
        Component message = plugin.color(args);
        player.sendMessage(message);
    }

    private void parseConsole(Player player, String args) {
        String command = args.replace("%player%", player.getName());
        player.getServer().dispatchCommand(player, command);
    }
}
