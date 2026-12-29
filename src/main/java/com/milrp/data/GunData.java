package com.milrp.data;

import net.kyori.adventure.key.Key;
import org.bukkit.Material;

import java.util.List;

public record GunData(
        String id,
        Material material,
        String name,
        Key model,
        Key aimModel,
        String ammoId,
        int magSize,
        double reloadTime,
        int fireRate,
        double damage,
        double headshotMultiplier,
        double range,
        double spread,
        double aimSpread,
        double recoil,
        int zoomLevel,
        String shootSound,
        String reloadSound,
        String emptySound,
        double bulletSpeed,
        boolean gravity,
        Key bulletModel,
        List<String> onHitActions
) {
}
