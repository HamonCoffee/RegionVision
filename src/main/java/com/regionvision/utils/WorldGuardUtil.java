package com.regionvision.utils;

import com.regionvision.RegionVisionPlugin;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldguard.LocalPlayer;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.bukkit.WorldGuardPlugin;
import com.sk89q.worldguard.protection.ApplicableRegionSet;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.managers.RegionManager;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import com.sk89q.worldguard.protection.regions.RegionContainer;
import com.sk89q.worldguard.protection.regions.RegionQuery;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;

public class WorldGuardUtil {
    private final RegionVisionPlugin plugin;

    public WorldGuardUtil(RegionVisionPlugin plugin) {
        this.plugin = plugin;
    }

    public ProtectedRegion getRegionAt(Location loc) {
        RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
        RegionManager regions = container.get(BukkitAdapter.adapt(loc.getWorld()));
        if (regions == null) {
            return null;
        }
        ApplicableRegionSet set = regions.getApplicableRegions(BukkitAdapter.asBlockVector(loc));
        return set.getRegions().stream().max(Comparator.comparingInt(ProtectedRegion::getPriority)).orElse(null);
    }

    // Highest-priority physical region at the location, or null when the area is free (global region is ignored).
    public ProtectedRegion getPhysicalRegionAt(Location loc) {
        RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
        RegionManager regions = container.get(BukkitAdapter.adapt(loc.getWorld()));
        if (regions == null) {
            return null;
        }
        ApplicableRegionSet set = regions.getApplicableRegions(BukkitAdapter.asBlockVector(loc));
        return set.getRegions().stream().filter(ProtectedRegion::isPhysicalArea).max(Comparator.comparingInt(ProtectedRegion::getPriority)).orElse(null);
    }

    public String getOwnersString(ProtectedRegion region) {
        Set<String> names = new LinkedHashSet<>();
        for (UUID uuid : region.getOwners().getUniqueIds()) {
            String name = null;
            try {
                name = Bukkit.getOfflinePlayer(uuid).getName();
            } catch (Throwable ignored) {
                // fall back to the raw UUID below
            }
            names.add(name != null ? name : uuid.toString());
        }
        names.addAll(region.getOwners().getPlayers());
        return names.isEmpty() ? "-" : String.join(", ", names);
    }

    public ProtectedRegion getRegionByName(World world, String name) {
        RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
        RegionManager regions = container.get(BukkitAdapter.adapt(world));
        if (regions == null) {
            return null;
        }
        return regions.getRegion(name);
    }

    public Set<String> getRegionNames(World world) {
        RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
        RegionManager regions = container.get(BukkitAdapter.adapt(world));
        if (regions == null) {
            return Collections.emptySet();
        }
        return regions.getRegions().keySet();
    }

    // Must be called from the main server thread: WorldGuard data is not thread-safe.
    public List<ProtectedRegion> getRegionsNear(Location center, int radius, int limit) {
        if (center.getWorld() == null) {
            return Collections.emptyList();
        }
        RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
        RegionManager regions = container.get(BukkitAdapter.adapt(center.getWorld()));
        if (regions == null) {
            return Collections.emptyList();
        }
        double minX = center.getX() - radius;
        double maxX = center.getX() + radius;
        double minZ = center.getZ() - radius;
        double maxZ = center.getZ() + radius;
        List<ProtectedRegion> result = new ArrayList<>();
        for (ProtectedRegion region : regions.getRegions().values()) {
            if (!region.isPhysicalArea()) {
                continue;
            }
            BlockVector3 rMin = region.getMinimumPoint();
            BlockVector3 rMax = region.getMaximumPoint();
            if (rMin.getX() > maxX || rMax.getX() + 1 < minX || rMin.getZ() > maxZ || rMax.getZ() + 1 < minZ) {
                continue;
            }
            result.add(region);
        }
        double px = center.getX();
        double pz = center.getZ();
        result.sort(Comparator.comparingDouble((ProtectedRegion r) -> distanceXZ(r, px, pz)).thenComparing(ProtectedRegion::getId));
        if (limit > 0 && result.size() > limit) {
            return new ArrayList<>(result.subList(0, limit));
        }
        return result;
    }

    // Horizontal distance from a point to the region's footprint (0 when inside).
    public static double distanceXZ(ProtectedRegion region, double x, double z) {
        double dx = Math.max(Math.max(region.getMinimumPoint().getX() - x, 0.0), x - (region.getMaximumPoint().getX() + 1));
        double dz = Math.max(Math.max(region.getMinimumPoint().getZ() - z, 0.0), z - (region.getMaximumPoint().getZ() + 1));
        return Math.sqrt(dx * dx + dz * dz);
    }

    public boolean canBuild(Player player, Location loc) {
        RegionContainer container = WorldGuard.getInstance().getPlatform().getRegionContainer();
        RegionQuery query = container.createQuery();
        LocalPlayer localPlayer = WorldGuardPlugin.inst().wrapPlayer(player);
        return query.testState(BukkitAdapter.adapt(loc), localPlayer, Flags.BUILD);
    }

    public boolean isMemberOrOwner(Player player, ProtectedRegion region) {
        LocalPlayer localPlayer = WorldGuardPlugin.inst().wrapPlayer(player);
        return region.isMember(localPlayer);
    }
}
