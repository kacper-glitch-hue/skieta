package pl.skypvp.skarpeta;

import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Cukrowy Haczyk (laska cukrowa): prawy klik przyciąga do Ciebie
 * gracza, na którego patrzysz.
 */
public final class LaskaManager {

    private final SkarpetaPlugin plugin;
    private final SkarpetaManager skarpeta;
    private final NamespacedKey key;
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final Map<UUID, Long> lastClick = new HashMap<>();

    private int cooldownSeconds;
    private double range;
    private boolean throughWalls = true;
    private double pullStrength;
    private double lift;
    private String itemsAdderId = "";
    private List<PotionEffect> userEffects = new ArrayList<>();
    private List<PotionEffect> targetEffects = new ArrayList<>();

    public LaskaManager(SkarpetaPlugin plugin, SkarpetaManager skarpeta) {
        this.plugin = plugin;
        this.skarpeta = skarpeta;
        this.key = new NamespacedKey(plugin, "laska");
    }

    public void reload() {
        var cfg = plugin.getConfig();
        cooldownSeconds = Math.max(0, cfg.getInt("laska.cooldown-seconds", 20));
        range = Math.max(2.0, cfg.getDouble("laska.range", 15.0));
        throughWalls = cfg.getBoolean("laska.through-walls", true);
        pullStrength = Math.max(0.1, cfg.getDouble("laska.pull-strength", 1.4));
        lift = Math.max(0.0, cfg.getDouble("laska.lift", 0.3));
        String id = cfg.getString("laska.itemsadder-id", "");
        itemsAdderId = id == null ? "" : id.trim();
        userEffects = readEffects(cfg.getConfigurationSection("laska.user-effects"));
        targetEffects = readEffects(cfg.getConfigurationSection("laska.target-effects"));
    }

    private List<PotionEffect> readEffects(ConfigurationSection section) {
        List<PotionEffect> list = new ArrayList<>();
        if (section == null) {
            return list;
        }
        for (String name : section.getKeys(false)) {
            ConfigurationSection e = section.getConfigurationSection(name);
            if (e == null) {
                continue;
            }
            PotionEffectType type = PotionEffectType.getByKey(
                    NamespacedKey.minecraft(name.toLowerCase(Locale.ROOT)));
            if (type == null) {
                plugin.getLogger().warning("Nieznany efekt w configu laski: " + name);
                continue;
            }
            int ticks = Math.max(1, (int) Math.round(e.getDouble("duration-seconds", 2) * 20));
            int amplifier = Math.max(0, e.getInt("amplifier", 0));
            list.add(new PotionEffect(type, ticks, amplifier, false, true, true));
        }
        return list;
    }

    private Component message(String name) {
        String s = plugin.getConfig().getString("laska.messages." + name);
        return skarpeta.color(s == null ? "" : s);
    }

    // ------------------------------------------------------------------ item

    public ItemStack createItem() {
        var cfg = plugin.getConfig();
        ItemStack stack = ItemsAdderHook.item(plugin, itemsAdderId);
        boolean fromItemsAdder = stack != null;
        if (stack == null) {
            Material material = Material.matchMaterial(cfg.getString("laska.item.material", "STICK"));
            if (material == null || material.isAir()) {
                material = Material.STICK;
            }
            stack = new ItemStack(material);
        }
        stack = stack.clone();
        stack.setAmount(1);

        ItemMeta meta = stack.getItemMeta();
        meta.displayName(skarpeta.color(cfg.getString("laska.item.name", "&cCukrowy Haczyk")));
        List<Component> lore = new ArrayList<>();
        for (String line : cfg.getStringList("laska.item.lore")) {
            lore.add(skarpeta.color(line));
        }
        meta.lore(lore);
        if (!fromItemsAdder) {
            int cmd = cfg.getInt("laska.item.custom-model-data", 0);
            if (cmd > 0) {
                meta.setCustomModelData(cmd);
            }
        }
        if (cfg.getBoolean("laska.item.glow", true)) {
            meta.setEnchantmentGlintOverride(true);
        }
        meta.getPersistentDataContainer().set(key, PersistentDataType.BYTE, (byte) 1);
        stack.setItemMeta(meta);
        return stack;
    }

    public boolean isLaska(ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return false;
        }
        if (item.getItemMeta().getPersistentDataContainer().has(key, PersistentDataType.BYTE)) {
            return true;
        }
        if (itemsAdderId.isEmpty()) {
            return false;
        }
        String id = ItemsAdderHook.idOf(item);
        return id != null && id.equalsIgnoreCase(itemsAdderId);
    }

    public void give(CommandSender sender, Player target, int amount) {
        ItemStack item = createItem();
        item.setAmount(Math.max(1, Math.min(64, amount)));
        var leftover = target.getInventory().addItem(item);
        for (ItemStack rest : leftover.values()) {
            target.getWorld().dropItemNaturally(target.getLocation(), rest);
        }
        String senderMsg = plugin.getConfig().getString("laska.messages.given-sender");
        sender.sendMessage(skarpeta.color(senderMsg == null ? "" : senderMsg.replace("%player%", target.getName())));
        target.sendMessage(message("given-target"));
        target.playSound(target.getLocation(), Sound.ENTITY_ITEM_PICKUP, 1f, 1f);
    }

    // ------------------------------------------------------------------ działanie

    public void use(Player player) {
        // jedno kliknięcie potrafi wywołać dwa eventy (powietrze + encja) - ignorujemy duplikat
        long click = System.currentTimeMillis();
        Long previous = lastClick.put(player.getUniqueId(), click);
        if (previous != null && click - previous < 150) {
            return;
        }
        if (skarpeta.inBlockedRegion(player)) {
            player.sendActionBar(message("blocked-region"));
            return;
        }
        long now = System.currentTimeMillis();
        Long until = cooldowns.get(player.getUniqueId());
        if (until != null && until > now) {
            long seconds = (until - now + 999) / 1000;
            String s = plugin.getConfig().getString("laska.messages.cooldown");
            player.sendActionBar(skarpeta.color(s == null ? "" : s.replace("%time%", String.valueOf(seconds))));
            return;
        }

        Player target = findTarget(player);
        if (target == null) {
            player.sendActionBar(message("no-target"));
            return;
        }
        if (skarpeta.inBlockedRegion(target)) {
            player.sendActionBar(message("blocked-region"));
            return;
        }

        drawTrail(player, target);
        pull(player, target);
        for (PotionEffect effect : targetEffects) {
            target.addPotionEffect(effect);
        }
        for (PotionEffect effect : userEffects) {
            player.addPotionEffect(effect);
        }
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 1f, 1.2f);
        if (cooldownSeconds > 0) {
            cooldowns.put(player.getUniqueId(), now + cooldownSeconds * 1000L);
        }
    }

    private Player findTarget(Player player) {
        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection();
        RayTraceResult hit = player.getWorld().rayTraceEntities(eye, direction, range, 0.5, candidate ->
                candidate instanceof Player other
                        && !other.getUniqueId().equals(player.getUniqueId())
                        && other.getGameMode() != GameMode.SPECTATOR
                        && player.canSee(other));
        if (hit == null || !(hit.getHitEntity() instanceof Player found)) {
            return null;
        }
        if (!throughWalls) {
            double distance = hit.getHitPosition().distance(eye.toVector());
            RayTraceResult wall = player.getWorld().rayTraceBlocks(eye, direction, distance,
                    FluidCollisionMode.NEVER, true);
            if (wall != null) {
                return null;
            }
        }
        return found;
    }

    private void pull(Player player, Player target) {
        if (throughWalls) {
            // przez ściany velocity nie zadziała (gracz uderzy w blok), więc teleportujemy
            // przed użytkownika w bezpieczne miejsce
            target.teleport(pullDestination(player, target), PlayerTeleportEvent.TeleportCause.PLUGIN);
            target.setVelocity(new Vector(0, 0, 0));
            target.setFallDistance(0f);
            return;
        }
        Vector toUser = player.getLocation().toVector().subtract(target.getLocation().toVector());
        double distance = toUser.length();
        if (distance < 0.1) {
            return;
        }
        double speed = Math.min(pullStrength, distance * 0.4 + 0.3);
        Vector velocity = toUser.normalize().multiply(speed);
        velocity.setY(Math.max(velocity.getY(), 0.0) + lift);
        target.setVelocity(velocity);
    }

    /** Miejsce tuż przed użytkownikiem (patrząc poziomo), a gdy zajęte - bliżej lub na nim. */
    private Location pullDestination(Player player, Player target) {
        Location base = player.getLocation();
        Vector dir = base.getDirection().setY(0);
        if (dir.lengthSquared() < 1.0E-4) {
            dir = new Vector(0, 0, 1);
        }
        dir.normalize();
        Location result = base.clone();
        for (double dist : new double[]{1.5, 1.0, 0.5}) {
            Location candidate = base.clone().add(dir.clone().multiply(dist));
            if (isFree(candidate)) {
                result = candidate;
                break;
            }
        }
        result.setYaw(target.getLocation().getYaw());
        result.setPitch(target.getLocation().getPitch());
        return result;
    }

    private boolean isFree(Location location) {
        var feet = location.getBlock();
        var head = feet.getRelative(0, 1, 0);
        return feet.isPassable() && head.isPassable() && !feet.isLiquid();
    }

    private void drawTrail(Player player, Player target) {
        World world = player.getWorld();
        Location from = player.getEyeLocation().clone().subtract(0, 0.25, 0);
        Location to = target.getLocation().clone().add(0, 1.0, 0);
        Vector step = to.toVector().subtract(from.toVector());
        double length = step.length();
        if (length < 0.1) {
            return;
        }
        step.normalize();
        int index = 0;
        for (double d = 0.5; d < length; d += 0.4) {
            Location point = from.clone().add(step.clone().multiply(d));
            Color color = (index++ % 2 == 0) ? Color.RED : Color.WHITE;
            world.spawnParticle(Particle.DUST, point, 1, 0, 0, 0, 0, new Particle.DustOptions(color, 1.3f));
        }
    }

    public void forget(UUID uuid) {
        cooldowns.remove(uuid);
        lastClick.remove(uuid);
    }
}
