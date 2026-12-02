package pl.skypvp.skarpeta;

import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.ApplicableRegionSet;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import com.sk89q.worldguard.protection.regions.RegionContainer;
import com.sk89q.worldguard.protection.regions.RegionQuery;
import org.bukkit.Location;

import java.util.Locale;
import java.util.Set;

/** Ładowana tylko gdy na serwerze jest WorldGuard. */
public final class WorldGuardHook implements RegionChecker {

    @Override
    public boolean isBlocked(Location location, Set<String> blockedRegions) {
        if (location == null || location.getWorld() == null || blockedRegions.isEmpty()) {
            return false;
        }
        RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
        RegionQuery query = container.createQuery();
        ApplicableRegionSet set = query.getApplicableRegions(BukkitAdapter.adapt(location));
        for (ProtectedRegion region : set) {
            if (blockedRegions.contains(region.getId().toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }
}
