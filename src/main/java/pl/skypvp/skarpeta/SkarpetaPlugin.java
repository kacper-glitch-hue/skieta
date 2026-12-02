package pl.skypvp.skarpeta;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class SkarpetaPlugin extends JavaPlugin implements TabExecutor {

    private SkarpetaManager manager;
    private LaskaManager laska;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        // dopisuje do config.yml nowe sekcje z wersji pluginu (np. po aktualizacji)
        getConfig().options().copyDefaults(true);
        saveConfig();

        manager = new SkarpetaManager(this);
        manager.reload();
        laska = new LaskaManager(this, manager);
        laska.reload();

        getServer().getPluginManager().registerEvents(new SkarpetaListener(manager), this);
        getServer().getPluginManager().registerEvents(new LaskaListener(laska), this);
        getServer().getPluginManager().registerEvents(new EventowkiCommandBridge(manager, laska), this);
        if (getCommand("skarpeta") != null) {
            getCommand("skarpeta").setExecutor(this);
            getCommand("skarpeta").setTabCompleter(this);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("skarpeta.admin")) {
            sender.sendMessage(manager.message("no-permission"));
            return true;
        }
        if (args.length == 0) {
            sender.sendMessage(manager.message("usage"));
            return true;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        if (sub.equals("reload")) {
            reloadConfig();
            manager.reload();
            laska.reload();
            sender.sendMessage(manager.message("reloaded"));
            return true;
        }
        if (sub.equals("give") || sub.equals("laska")) {
            Player target;
            if (args.length >= 2) {
                target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage(manager.message("player-not-found").replaceText(
                            b -> b.matchLiteral("%player%").replacement(args[1])));
                    return true;
                }
            } else if (sender instanceof Player p) {
                target = p;
            } else {
                sender.sendMessage(manager.message("usage"));
                return true;
            }
            int amount = 1;
            if (args.length >= 3) {
                try {
                    amount = Integer.parseInt(args[2]);
                } catch (NumberFormatException ignored) {
                    amount = 1;
                }
            }
            if (sub.equals("laska")) {
                laska.give(sender, target, amount);
            } else {
                manager.give(sender, target, amount);
            }
            return true;
        }
        sender.sendMessage(manager.message("usage"));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (!sender.hasPermission("skarpeta.admin")) {
            return out;
        }
        if (args.length == 1) {
            for (String s : List.of("give", "laska", "reload")) {
                if (s.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(s);
                }
            }
        } else if (args.length == 2 && (args[0].equalsIgnoreCase("give") || args[0].equalsIgnoreCase("laska"))) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase(Locale.ROOT).startsWith(args[1].toLowerCase(Locale.ROOT))) {
                    out.add(p.getName());
                }
            }
        }
        return out;
    }
}
