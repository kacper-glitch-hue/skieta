package pl.skypvp.skarpeta;

import org.bukkit.Location;

import java.util.Set;

public interface RegionChecker {
    boolean isBlocked(Location location, Set<String> blockedRegions);
}
