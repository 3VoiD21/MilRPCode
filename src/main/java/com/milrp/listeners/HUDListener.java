package com.milrp.listeners;

import com.milrp.MilRPItems;
import com.milrp.glyphs.GlyphManager;
import net.kyori.adventure.key.Key;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Слушатель для обновления HUD и TabList.
 */
public class HUDListener implements Listener {
    private final MilRPItems plugin;
    private final GlyphManager glyphManager;
    
    public HUDListener(MilRPItems plugin, GlyphManager glyphManager) {
        this.plugin = plugin;
        this.glyphManager = glyphManager;
    }
    
    /**
     * Обновляет HUD при входе игрока на сервер.
     */
    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        
        // Инициализируем HUD для нового игрока
        updateHUD(player);
        
        // Обновляем TabList
        updateTabList(player);
    }
    
    /**
     * Очищает HUD при выходе игрока.
     */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        
        // Очищаем HUD при выходе
        clearHUD(player);
    }
    
    /**
     * Обновляет HUD для игрока.
     * Показывает аmmo оружия, здоровье, броню.
     */
    public void updateHUD(Player player) {
        // Пока заглушка - в будущем добавим BossBar или Scoreboard
        // Основная логика будет в MilRPItems для отображения HUD
        updateHUDWithAmmo(player);
    }
    
    /**
     * Обновляет HUD с отображением патронов в оружии.
     */
    public void updateHUDWithAmmo(Player player) {
        // Проверяем, что у игрока есть оружие MilRP
        // Для демо показываем сообщение в ActionBar
    }
    
    /**
     * Очищает HUD для игрока.
     */
    public void clearHUD(Player player) {
        // Очистка всех HUD-элементов
    }
    
    /**
     * Обновляет TabList с иконками для игроков.
     */
    public void updateTabList(Player player) {
        // Пока заглушка - в будущем добавим иконки в PlayerListHeaderFooter
    }
    
    /**
     * Получает Key для шрифта иконок.
     */
    public Key getIconFontKey() {
        return glyphManager.getIconFont();
    }
    
    /**
     * Получает Key для шрифта HUD.
     */
    public Key getHUDFontKey() {
        return glyphManager.getHUDFont();
    }
}
