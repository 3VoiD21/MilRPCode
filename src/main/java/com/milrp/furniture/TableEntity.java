package com.milrp.furniture;

import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;

/**
 * Реализация кастомной сущности для стола.
 * Добавляет механику взаимодействия с предметами на столе.
 */
public class TableEntity extends FurnitureEntity {

    private final float tableLength;
    private final float tableHeight;

    public TableEntity(Interaction interaction, float length) {
        super(interaction);
        this.tableLength = Math.max(1.0f, Math.min(length, 4.0f));
        this.tableHeight = 0.8f;
        
        // Настройка Interaction-сущности
        interaction.setInteractionWidth(tableLength);
        interaction.setInteractionHeight(tableHeight);
    }

    @Override
    public void onInteract(Player player) {
        // Здесь можно добавить логику взаимодействия с предметами на столе
        // Например, открытие меню хранения или крафта
        
        player.sendMessage("Вы взаимодействовали со столом!");
    }

    @Override
    public void onDamage(float damage) {
        // Кастомная логика при ударе
        // Например, предметы на столе могут упасть
    }

    @Override
    public void update() {
        // Обновление состояния стола
    }

    /**
     * Получает длину стола.
     */
    public float getTableLength() {
        return tableLength;
    }

    /**
     * Получает высоту стола.
     */
    public float getTableHeight() {
        return tableHeight;
    }
}
