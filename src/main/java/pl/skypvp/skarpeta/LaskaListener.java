package pl.skypvp.skarpeta;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;

public final class LaskaListener implements Listener {

    private final LaskaManager manager;

    public LaskaListener(LaskaManager manager) {
        this.manager = manager;
    }

    // Prawy klik w powietrze / blok. Wcześniej tu było setCancelled(true) przed sprawdzeniem
    // useItemInHand(), które po anulowaniu zawsze zwraca DENY - przez to laska nigdy nie działała.
    @EventHandler(priority = EventPriority.HIGH)
    public void onUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (!manager.isLaska(event.getItem())) {
            return;
        }
        event.setCancelled(true);
        manager.use(event.getPlayer());
    }

    // Prawy klik bezpośrednio na gracza z bliska (wtedy może nie przyjść event z powietrza)
    @EventHandler(priority = EventPriority.HIGH)
    public void onUseOnEntity(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Player player = event.getPlayer();
        if (!manager.isLaska(player.getInventory().getItemInMainHand())) {
            return;
        }
        event.setCancelled(true);
        manager.use(player);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        manager.forget(event.getPlayer().getUniqueId());
    }
}
