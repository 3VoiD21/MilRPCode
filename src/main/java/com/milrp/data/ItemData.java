package com.milrp.data;

import net.kyori.adventure.key.Key;
import org.bukkit.Material;

import java.util.List;

public record ItemData(
        String id,
        Material material,
        String name,
        Key model,
        String type,
        int stackSize,
        List<Action> useActions
) {
    public record Action(
            String type,
            String value,
            int delay,
            int cooldown,
            boolean consume
    ) {
    }
}
