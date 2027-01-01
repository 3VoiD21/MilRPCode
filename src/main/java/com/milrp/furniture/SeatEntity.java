package com.milrp.furniture;

import org.bukkit.Location;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.UUID;

/**
 * Реализация кастомной сущности для скамейки.
 * Добавляет механику сидения через passenger-систему.
 */
public class SeatEntity extends FurnitureEntity {

    private final float seatHeight;
    private final float seatLength;

    public SeatEntity(Interaction interaction, float length) {
        super(interaction);
        this.seatLength = Math.max(0.8f, Math.min(length, 3.0f));
        this.seatHeight = 0.45f;
        
        // Настройка Interaction-сущности
        interaction.setInteractionWidth(seatLength);
        interaction.setInteractionHeight(seatHeight);
    }

    @Override
    public void onInteract(Player player) {
        // Если скамейка занята
        if (interaction.getPassengers().size() > 0) {
            player.sendMessage("Скамейка занята!");
            return;
        }

        // Сесть на скамейку
        sit(player);
    }

    /**
     * Игрок садится на скамейку.
     */
    public void sit(Player player) {
        if (interaction.getPassengers().size() > 0) {
            player.sendMessage("Скамейка занята!");
            return;
        }

        // Ставим игрока на скамейку
        Location sitLocation = getLocation().clone();
        sitLocation.setY(sitLocation.getY() + seatHeight - 0.2); // Немного ниже центра
        
        player.teleport(sitLocation);
        player.setFallDistance(0);
        
        // Добавляем игрока как пассажира
        interaction.addPassenger(player);
    }

    /**
     * Игрок встает с скамейки.
     */
    public void stand(Player player) {
        if (!interaction.getPassengers().contains(player)) return;

        // Удаляем игрока из пассажиров
        interaction.eject();
        
        // Ставим игрока рядом со скамейкой
        Location standLocation = getLocation().clone();
        standLocation.add(getLocation().getDirection().multiply(-1));
        standLocation.setY(getLocation().getY() + seatHeight - 0.2);
        
        player.teleport(standLocation);
        player.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 1, 0, false, false));
    }

    @Override
    public void onDamage(float damage) {
        // Кастомная логика при ударе (можно добавить эффекты)
        // Например, если удар по занятом скамейке - все встают
        if (interaction.getPassengers().size() > 0) {
            for (org.bukkit.entity.Entity passenger : interaction.getPassengers()) {
                if (passenger instanceof Player player) {
                    stand(player);
                }
            }
        }
    }

    @Override
    public void update() {
        // Обновление состояния
        // Проверяем, что все пассажиры на месте
        for (org.bukkit.entity.Entity passenger : interaction.getPassengers()) {
            if (passenger instanceof Player player) {
                if (player.getLocation().distance(getLocation()) > 2.0) {
                    // Игрок ушел - выгоняем
                    interaction.eject();
                }
            }
        }
    }

    /**
     * Проверяет, сидит ли игрок на скамейке.
     */
    public boolean isOccupied() {
        return interaction.getPassengers().size() > 0;
    }

    /**
     * Получает игрока, сидящего на скамейке.
     */
    public Player getOccupant() {
        if (interaction.getPassengers().size() > 0) {
            org.bukkit.entity.Entity passenger = interaction.getPassengers().get(0);
            if (passenger instanceof Player player) {
                return player;
            }
        }
        return null;
    }

    /**
     * Получает длину скамейки.
     */
    public float getSeatLength() {
        return seatLength;
    }
}
