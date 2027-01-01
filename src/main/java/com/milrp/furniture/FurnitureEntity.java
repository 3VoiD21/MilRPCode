package com.milrp.furniture;

import org.bukkit.Location;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;

import java.util.UUID;

/**
 * Базовый класс для кастомных сущностей мебели.
 * Использует Interaction-сущности для обработки взаимодействий.
 */
public abstract class FurnitureEntity {

    private final UUID uniqueId;
    protected Interaction interaction;

    public FurnitureEntity(Interaction interaction) {
        this.uniqueId = interaction.getUniqueId();
        this.interaction = interaction;
    }

    /**
     * Уникальный идентификатор сущности.
     */
    public UUID getUniqueId() {
        return uniqueId;
    }

    /**
     * Получает Interaction-сущность.
     */
    public Interaction getInteraction() {
        return interaction;
    }

    /**
     * Получает локацию сущности.
     */
    public Location getLocation() {
        return interaction.getLocation();
    }

    /**
     * Проверяет, активна ли сущность.
     */
    public boolean isValid() {
        return interaction != null && interaction.isValid();
    }

    /**
     * Удаляет сущность.
     */
    public void remove() {
        if (interaction != null && interaction.isValid()) {
            interaction.remove();
        }
    }

    /**
     * Обработка взаимодействия с игроком (ПКМ).
     */
    public abstract void onInteract(Player player);

    /**
     * Обработка удара по сущности (ЛКМ).
     */
    public abstract void onDamage(float damage);

    /**
     * Получает ширину хитбокса.
     */
    public float getWidth() {
        return interaction.getInteractionWidth();
    }

    /**
     * Получает высоту хитбокса.
     */
    public float getHeight() {
        return interaction.getInteractionHeight();
    }

    /**
     * Получает глубину хитбокса (приблизительно равна ширине).
     */
    public float getDepth() {
        return interaction.getInteractionWidth();
    }

    /**
     * Проверяет, находится ли игрок в зоне сущности.
     */
    public boolean isPlayerInRange(Player player, double range) {
        return player.getLocation().distance(getLocation()) <= range;
    }

    /**
     * Обновляет состояние сущности.
     */
    public abstract void update();
}
