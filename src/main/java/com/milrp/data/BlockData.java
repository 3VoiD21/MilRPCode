package com.milrp.data;

import net.kyori.adventure.key.Key;

import java.util.List;

public record BlockData(
        String id,
        String name,
        Key model,
        String action,
        List<String> menuItems,
        List<CraftItem> crafts,
        int rows,
        String guiGlyph,
        String titleGlyph,
        int hits
) {
    public record CraftItem(String key, String result, int resultAmount, String costItem, int costAmount) {
    }
}
