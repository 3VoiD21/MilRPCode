package com.milrp.data;

import net.kyori.adventure.key.Key;
import org.bukkit.Material;

import java.util.List;

public class GunData {
    private final String id;
    private Material material;
    private String name;
    private Key model;
    private Key aimModel;
    private String ammoId;
    private int magSize;
    private double reloadTime;
    private int fireRate;
    private double damage;
    private double headshotMultiplier;
    private double range;
    private double spread;
    private double aimSpread;
    private double recoil;
    private int zoomLevel;
    private String shootSound;
    private String reloadSound;
    private String emptySound;
    private double bulletSpeed;
    private boolean gravity;
    private Key bulletModel;
    private List<String> onHitActions;

    public GunData(String id, Material material, String name, Key model, Key aimModel, String ammoId,
                   int magSize, double reloadTime, int fireRate, double damage, double headshotMultiplier,
                   double range, double spread, double aimSpread, double recoil, int zoomLevel,
                   String shootSound, String reloadSound, String emptySound, double bulletSpeed,
                   boolean gravity, Key bulletModel, List<String> onHitActions) {
        this.id = id;
        this.material = material;
        this.name = name;
        this.model = model;
        this.aimModel = aimModel;
        this.ammoId = ammoId;
        this.magSize = magSize;
        this.reloadTime = reloadTime;
        this.fireRate = fireRate;
        this.damage = damage;
        this.headshotMultiplier = headshotMultiplier;
        this.range = range;
        this.spread = spread;
        this.aimSpread = aimSpread;
        this.recoil = recoil;
        this.zoomLevel = zoomLevel;
        this.shootSound = shootSound;
        this.reloadSound = reloadSound;
        this.emptySound = emptySound;
        this.bulletSpeed = bulletSpeed;
        this.gravity = gravity;
        this.bulletModel = bulletModel;
        this.onHitActions = onHitActions;
    }

    // Getters
    public String id() { return id; }
    public Material material() { return material; }
    public String name() { return name; }
    public Key model() { return model; }
    public Key aimModel() { return aimModel; }
    public String ammoId() { return ammoId; }
    public int magSize() { return magSize; }
    public double reloadTime() { return reloadTime; }
    public int fireRate() { return fireRate; }
    public double damage() { return damage; }
    public double headshotMultiplier() { return headshotMultiplier; }
    public double range() { return range; }
    public double spread() { return spread; }
    public double aimSpread() { return aimSpread; }
    public double recoil() { return recoil; }
    public int zoomLevel() { return zoomLevel; }
    public String shootSound() { return shootSound; }
    public String reloadSound() { return reloadSound; }
    public String emptySound() { return emptySound; }
    public double bulletSpeed() { return bulletSpeed; }
    public boolean gravity() { return gravity; }
    public Key bulletModel() { return bulletModel; }
    public List<String> onHitActions() { return onHitActions; }

    // Setters для динамической настройки
    public void setMaterial(Material material) { this.material = material; }
    public void setName(String name) { this.name = name; }
    public void setModel(Key model) { this.model = model; }
    public void setAimModel(Key aimModel) { this.aimModel = aimModel; }
    public void setAmmoId(String ammoId) { this.ammoId = ammoId; }
    public void setMagSize(int magSize) { this.magSize = magSize; }
    public void setReloadTime(double reloadTime) { this.reloadTime = reloadTime; }
    public void setFireRate(int fireRate) { this.fireRate = fireRate; }
    public void setDamage(double damage) { this.damage = damage; }
    public void setHeadshotMultiplier(double headshotMultiplier) { this.headshotMultiplier = headshotMultiplier; }
    public void setRange(double range) { this.range = range; }
    public void setSpread(double spread) { this.spread = spread; }
    public void setAimSpread(double aimSpread) { this.aimSpread = aimSpread; }
    public void setRecoil(double recoil) { this.recoil = recoil; }
    public void setZoomLevel(int zoomLevel) { this.zoomLevel = zoomLevel; }
    public void setShootSound(String shootSound) { this.shootSound = shootSound; }
    public void setReloadSound(String reloadSound) { this.reloadSound = reloadSound; }
    public void setEmptySound(String emptySound) { this.emptySound = emptySound; }
    public void setBulletSpeed(double bulletSpeed) { this.bulletSpeed = bulletSpeed; }
    public void setGravity(boolean gravity) { this.gravity = gravity; }
    public void setBulletModel(Key bulletModel) { this.bulletModel = bulletModel; }
    public void setOnHitActions(List<String> onHitActions) { this.onHitActions = onHitActions; }
}
