package pl.skypvp.skarpeta;

import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;

/** Dostęp do API ItemsAdder przez refleksję (bez zależności przy kompilacji). */
final class ItemsAdderHook {

    private ItemsAdderHook() {
    }

    static boolean present() {
        return Bukkit.getPluginManager().getPlugin("ItemsAdder") != null;
    }

    /** Zwraca item z ItemsAdder o podanym ID (namespace:id) albo null. */
    static ItemStack item(SkarpetaPlugin plugin, String id) {
        if (id == null || id.isBlank() || !present()) {
            return null;
        }
        try {
            Class<?> customStack = Class.forName("dev.lone.itemsadder.api.CustomStack");
            Object stack = customStack.getMethod("getInstance", String.class).invoke(null, id);
            if (stack == null) {
                plugin.getLogger().warning("ItemsAdder nie zna itemu '" + id
                        + "' - sprawdź /iazip. Używam zwykłego materiału.");
                return null;
            }
            return (ItemStack) customStack.getMethod("getItemStack").invoke(stack);
        } catch (Throwable t) {
            plugin.getLogger().warning("Nie udało się pobrać itemu z ItemsAdder: " + t);
            return null;
        }
    }

    /** Zwraca namespace:id itemu z ItemsAdder albo null, gdy to nie jest item ItemsAdder. */
    static String idOf(ItemStack item) {
        if (item == null || !present()) {
            return null;
        }
        try {
            Class<?> customStack = Class.forName("dev.lone.itemsadder.api.CustomStack");
            Object stack = customStack.getMethod("byItemStack", ItemStack.class).invoke(null, item);
            if (stack == null) {
                return null;
            }
            Object id = customStack.getMethod("getNamespacedID").invoke(stack);
            return id == null ? null : id.toString();
        } catch (Throwable t) {
            return null;
        }
    }
}
