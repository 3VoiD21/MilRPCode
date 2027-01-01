package com.milrp.api;

import com.milrp.MilRPItems;
import com.milrp.glyphs.GlyphManager;
import net.kyori.adventure.key.Key;
import org.bukkit.entity.Player;

import java.util.Map;

/**
 * API для работы с кастомными иконками и глифами.
 * Предоставляет публичный доступ для других плагинов.
 */
public class IconAPI {
    private final MilRPItems plugin;
    private final GlyphManager glyphManager;
    
    public IconAPI(MilRPItems plugin, GlyphManager glyphManager) {
        this.plugin = plugin;
        this.glyphManager = glyphManager;
    }
    
    // ===================== REGISTRATION =====================
    
    /**
     * Регистрирует новую иконку.
     * @param iconId ID иконки (например, "milrp:ammo_545")
     * @param unicodePoint Unicode точка (опционально, если null - автоматически генерируется)
     * @return true если регистрация успешна
     */
    public boolean registerIcon(String iconId, Character unicodePoint) {
        if (iconId == null || iconId.isEmpty()) {
            return false;
        }
        
        // Генерируем глиф
        String glyph = glyphManager.getIconGlyph(iconId);
        
        // Если передан конкретный unicodePoint, можно добавить валидацию
        if (unicodePoint != null) {
            // В будущем можно добавить проверку конфликта
        }
        
        return true;
    }
    
    /**
     * Регистрирует несколько иконок сразу.
     * @param iconIds Массив ID иконок
     */
    public void registerIcons(String... iconIds) {
        if (iconIds == null) return;
        
        for (String iconId : iconIds) {
            registerIcon(iconId, null);
        }
    }
    
    // ===================== GETTERS =====================
    
    /**
     * Получает глиф для иконки.
     * @param iconId ID иконки
     * @return Глиф (строка Unicode символа) или null если не найдено
     */
    public String getIconGlyph(String iconId) {
        if (iconId == null) return null;
        return glyphManager.getIconGlyph(iconId);
    }
    
    /**
     * Получает чат-глиф.
     * @param id ID для чат-глифа
     * @return Глиф
     */
    public String getChatGlyph(String id) {
        if (id == null) return null;
        return glyphManager.getChatGlyph(id);
    }
    
    /**
     * Получает HUD-глиф.
     * @param type Тип HUD (ammo, health, etc)
     * @return Глиф
     */
    public String getHUDGlyph(String type) {
        if (type == null) return null;
        return glyphManager.getHUDGlyph(type);
    }
    
    // ===================== FONTS =====================
    
    /**
     * Получает Key для шрифта гильдий.
     */
    public Key getGlyphFont() {
        return glyphManager.getGlyphFont();
    }
    
    /**
     * Получает Key для шрифта иконок.
     */
    public Key getIconFont() {
        return glyphManager.getIconFont();
    }
    
    /**
     * Получает Key для шрифта HUD.
     */
    public Key getHUDFont() {
        return glyphManager.getHUDFont();
    }
    
    // ===================== FORMAT =====================
    
    /**
     * Форматирует сообщение с заменой тегов на иконки.
     * @param message Сообщение с тегами [icon:xxx]
     * @return Отформатированное сообщение с глифами
     */
    public String formatWithIcons(String message) {
        return glyphManager.formatWithGlyphs(message);
    }
    
    /**
     * Отправляет сообщение с иконкой игроку.
     * @param player Игрок
     * @param message Сообщение
     * @param iconId ID иконки
     */
    public void sendMessageWithIcon(Player player, String message, String iconId) {
        String glyph = glyphManager.getIconGlyph(iconId);
        if (glyph != null) {
            String formatted = glyph + " " + message;
            player.sendMessage(net.kyori.adventure.text.Component.text(formatted));
        }
    }
    
    // ===================== CACHE =====================
    
    /**
     * Очищает кэш иконок.
     */
    public void clearCache() {
        glyphManager.clearCache();
    }
    
    /**
     * Получает кэш иконок.
     * @return Map<String, String> - ID -> Глиф
     */
    public Map<String, String> getIconCache() {
        return glyphManager.getIconCache();
    }
}
