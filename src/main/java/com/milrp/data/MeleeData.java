package com.milrp.data;

import net.kyori.adventure.key.Key;
import org.bukkit.Material;

import java.util.List;

public record MeleeData(
        String id,
        Material material,
        String name,
        Key model,
        double damage,
        double attackSpeed,
        List<String> onHitActions,
        double launchStrength,
        int cooldownSeconds,
        List<String> effects,
        String sound,
        String particle
) {
}
