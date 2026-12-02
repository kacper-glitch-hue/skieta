package pl.skypvp.skarpeta;

import com.destroystokyo.paper.event.server.AsyncTabCompleteEvent;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.server.ServerCommandEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pozwala używać skarpety w komendzie eventówek:
 * /eventowki give <gracz> skarpeta|laska [ilosc]
 * Komenda jest przechwytywana zanim zobaczy ją skypvp-core (które nie zna tej eventówki).
 */
public final class EventowkiCommandBridge implements Listener {

    private static final String PERMISSION = "core.eventowki.admin";

    private final SkarpetaManager manager;
    private final LaskaManager laska;

    public EventowkiCommandBridge(SkarpetaManager manager, LaskaManager laska) {
        this.manager = manager;
        this.laska = laska;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlayerCommand(PlayerCommandPreprocessEvent event) {
        String message = event.getMessage();
        if (message.length() < 2) {
            return;
        }
        if (handle(event.getPlayer(), message.substring(1))) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onServerCommand(ServerCommandEvent event) {
        if (handle(event.getSender(), event.getCommand())) {
            event.setCancelled(true);
        }
    }

    private boolean isEventowkiRoot(String token) {
        String root = token.toLowerCase(Locale.ROOT);
        int colon = root.indexOf(':');
        if (colon >= 0) {
            root = root.substring(colon + 1);
        }
        return root.equals("eventowki") || root.equals("eventowka");
    }

    private boolean handle(CommandSender sender, String line) {
        String[] parts = line.trim().split("\\s+");
        if (parts.length < 4 || !isEventowkiRoot(parts[0])) {
            return false;
        }
        String itemName = parts[3].toLowerCase(Locale.ROOT);
        if (!parts[1].equalsIgnoreCase("give") || !(itemName.equals("skarpeta") || itemName.equals("laska"))) {
            return false;
        }
        if (!sender.hasPermission(PERMISSION)) {
            // niech skypvp-core pokaże własny komunikat o braku uprawnień
            return false;
        }
        Player target = Bukkit.getPlayer(parts[2]);
        if (target == null || !target.isOnline()) {
            sender.sendMessage(manager.message("player-not-found").replaceText(
                    b -> b.matchLiteral("%player%").replacement(parts[2])));
            return true;
        }
        int amount = 1;
        if (parts.length >= 5) {
            try {
                amount = Integer.parseInt(parts[4]);
            } catch (NumberFormatException ignored) {
                amount = 1;
            }
        }
        if (itemName.equals("laska")) {
            laska.give(sender, target, amount);
        } else {
            manager.give(sender, target, amount);
        }
        return true;
    }

    @EventHandler
    public void onTabComplete(AsyncTabCompleteEvent event) {
        String buffer = event.getBuffer();
        if (buffer == null || !buffer.startsWith("/")) {
            return;
        }
        String[] parts = buffer.substring(1).split(" ", -1);
        if (parts.length != 4 || !isEventowkiRoot(parts[0]) || !parts[1].equalsIgnoreCase("give")) {
            return;
        }
        if (!event.getSender().hasPermission(PERMISSION)) {
            return;
        }
        String partial = parts[3].toLowerCase(Locale.ROOT);
        List<String> completions = new ArrayList<>(event.getCompletions());
        boolean changed = false;
        for (String name : List.of("skarpeta", "laska")) {
            if (name.startsWith(partial) && !completions.contains(name)) {
                completions.add(name);
                changed = true;
            }
        }
        if (changed) {
            event.setCompletions(completions);
        }
    }
}
