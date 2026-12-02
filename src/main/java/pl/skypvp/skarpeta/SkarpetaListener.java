package pl.skypvp.skarpeta;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class SkarpetaListener implements Listener {

    private final SkarpetaManager manager;

    public SkarpetaListener(SkarpetaManager manager) {
        this.manager = manager;
    }

    // MONITOR + ignoreCancelled: reagujemy tylko na realne trafienia
    // (np. region z pvp deny anuluje event, więc skarpeta nie zadziała)
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player damager && event.getEntity() instanceof Player victim) {
            manager.onHit(damager, victim);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        manager.forget(event.getPlayer().getUniqueId());
    }
}
