package com.milrp.glyphs;

import com.milrp.MilRPItems;
import net.kyori.adventure.key.Key;

import java.util.HashMap;
import java.util.Map;

/**
 * Менеджер кастомных глифов для отображения иконок в чате, табе и HUD.
 */
public class GlyphManager {
    private final MilRPItems plugin;
    
    // Кастомные глифы для разных целей
    private static final Key GUILDED_GLYPH_KEY = Key.key("milrp", "glyphs");
    private static final Key ICON_GLYPH_KEY = Key.key("milrp", "icons");
    private static final Key HUD_GLYPH_KEY = Key.key("milrp", "hud");
    
    // Кэш зарегистрированных иконок по ID
    private final Map<String, String> iconCache = new HashMap<>();
    
    // Стандартные глифы (уникальные Unicode точки)
    private static final char GUILDED_PREFIX = '\uE000';
    private static final char ICON_PREFIX = '\uE010';
    private static final char HUD_PREFIX = '\uE020';
    
    public GlyphManager(MilRPItems plugin) {
        this.plugin = plugin;
    }
    
    /**
     * Регистрирует иконку по ID из конфига.
     */
    public void registerIcon(String iconId) {
        if (iconId == null || iconId.isEmpty()) {
            return;
        }
        int hash = iconId.hashCode();
        char glyph = (char) (ICON_PREFIX + (Math.abs(hash) % 100));
        iconCache.put(iconId, String.valueOf(glyph));
    }
    
    /**
     * Получает глиф для иконки.
     */
    public String getIconGlyph(String iconId) {
        if (iconId == null || iconId.isEmpty()) {
            return null;
        }
        if (iconCache.containsKey(iconId)) {
            return iconCache.get(iconId);
        }
        // Генерируем глиф на основе хеша ID
        int hash = iconId.hashCode();
        char glyph = (char) (ICON_PREFIX + (Math.abs(hash) % 100));
        iconCache.put(iconId, String.valueOf(glyph));
        return String.valueOf(glyph);
    }
    
    /**
     * Получает глиф для чат-сообщения (с префиксом для гильдии).
     */
    public String getChatGlyph(String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        int hash = id.hashCode();
        char glyph = (char) (GUILDED_PREFIX + (Math.abs(hash) % 100));
        return String.valueOf(glyph);
    }
    
    /**
     * Получает глиф для HUD (здоровье, броня, патроны).
     */
    public String getHUDGlyph(String type) {
        if (type == null || type.isEmpty()) {
            return null;
        }
        int hash = type.hashCode();
        char glyph = (char) (HUD_PREFIX + (Math.abs(hash) % 50));
        return String.valueOf(glyph);
    }
    
    /**
     * Форматирует сообщение с глифами.
     */
    public String formatWithGlyphs(String message, String... placeholders) {
        if (message == null) {
            return "";
        }
        StringBuilder result = new StringBuilder(message);
        
        // Заменяем [glyph:xxx] на соответствующие глифы
        for (Map.Entry<String, String> entry : iconCache.entrySet()) {
            String placeholder = "[" + entry.getKey() + "]";
            String glyph = entry.getValue();
            String regex = "\\[glyph:" + entry.getKey() + "\\]";
            result = new StringBuilder(result.toString().replaceAll(regex, glyph));
        }
        
        return result.toString();
    }
    
    /**
     * Очищает кэш иконок.
     */
    public void clearCache() {
        iconCache.clear();
    }
    
    // ===================== GETTERS =====================
    
    public Key getGlyphFont() {
        return GUILDED_GLYPH_KEY;
    }
    
    public Key getIconFont() {
        return ICON_GLYPH_KEY;
    }
    
    public Key getHUDFont() {
        return HUD_GLYPH_KEY;
    }
    
    public Map<String, String> getIconCache() {
        return iconCache;
    }
}
