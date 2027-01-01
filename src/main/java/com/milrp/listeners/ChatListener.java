package com.milrp.listeners;

import com.milrp.MilRPItems;
import com.milrp.glyphs.GlyphManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Слушатель чата для замены тегов на кастомные иконки.
 */
public class ChatListener implements Listener {
    private final MilRPItems plugin;
    private final GlyphManager glyphManager;
    
    // Паттерн для поиска [icon:xxx] в сообщениях
    private static final Pattern ICON_PATTERN = Pattern.compile("\\[icon:(.+?)\\]");
    
    public ChatListener(MilRPItems plugin, GlyphManager glyphManager) {
        this.plugin = plugin;
        this.glyphManager = glyphManager;
    }
    
    /**
     * Обрабатывает чат-сообщения и заменяет теги на иконки.
     */
    @EventHandler
    public void onChat(io.papermc.paper.event.player.AsyncChatEvent event) {
        Player player = event.getPlayer();
        String message = PlainTextComponentSerializer.plainText().serialize(event.message());
        
        // Проверяем, есть ли теги иконок в сообщении
        Matcher matcher = ICON_PATTERN.matcher(message);
        if (!matcher.find()) {
            return;
        }
        
        // Восстанавливаем оригинальное сообщение после замены
        StringBuilder result = new StringBuilder(message);
        int offset = 0;
        
        while (matcher.find()) {
            String iconId = matcher.group(1);
            String glyph = glyphManager.getIconGlyph(iconId);
            
            int start = matcher.start() + offset;
            int end = matcher.end() + offset;
            
            // Заменяем [icon:xxx] на глиф
            result.delete(start, end);
            result.insert(start, glyph);
            
            offset += glyph.length() - (end - start);
        }
        
        // Создаем компонент с кастомным шрифтом
        Component coloredComponent = LegacyComponentSerializer.legacyAmpersand()
                .deserialize(result.toString());
        
        // Используем кастомный шрифт
        Component finalComponent = Component.text()
                .append(coloredComponent)
                .font(glyphManager.getIconFont())
                .build();
        
        // Отправляем всем игрокам
        event.message(finalComponent);
    }
    
    /**
     * Отправляет сообщение с иконкой конкретному игроку.
     */
    public void sendMessageWithIcon(Player player, String message, String iconId) {
        String glyph = glyphManager.getIconGlyph(iconId);
        if (glyph == null) return;
        
        Component component = LegacyComponentSerializer.legacyAmpersand()
                .deserialize(glyph + " " + message);
        
        player.sendMessage(component);
    }
    
    /**
     * Отправляет системное сообщение с иконкой (например, уведомления).
     */
    public void sendSystemMessage(Player player, String message, String iconId) {
        String glyph = glyphManager.getHUDGlyph("system");
        if (glyph == null) return;
        
        Component component = LegacyComponentSerializer.legacyAmpersand()
                .deserialize(glyph + " &7" + message);
        
        player.sendMessage(component);
    }
    
    /**
     * Отправляет сообщение с иконкой в HUD (низ экрана).
     */
    public void sendHUDMessage(Player player, String message, String iconId) {
        String glyph = glyphManager.getHUDGlyph("hud");
        if (glyph == null) return;
        
        Component component = Component.text()
                .append(Component.text(glyph + " "))
                .append(LegacyComponentSerializer.legacyAmpersand().deserialize(message))
                .font(glyphManager.getHUDFont())
                .build();
        
        player.sendActionBar(component);
    }
}
