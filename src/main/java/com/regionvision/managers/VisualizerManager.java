package com.regionvision.managers;

import com.regionvision.RegionVisionPlugin;
import com.regionvision.utils.GeometryUtil;
import com.regionvision.utils.GeometryUtil.RegionShape;
import com.regionvision.utils.WorldGuardUtil;
import com.sk89q.worldedit.IncompleteRegionException;
import com.sk89q.worldedit.LocalSession;
import com.sk89q.worldedit.WorldEdit;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldedit.bukkit.WorldEditPlugin;
import com.sk89q.worldedit.math.BlockVector2;
import com.sk89q.worldedit.regions.Region;
import com.sk89q.worldedit.session.SessionOwner;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import com.sk89q.worldguard.protection.regions.ProtectedPolygonalRegion;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

public class VisualizerManager {
    private final RegionVisionPlugin plugin;
    private final Map<UUID, BukkitTask> activeTasks = new ConcurrentHashMap<>();
    private final Map<UUID, BukkitTask> activeSelectionTasks = new ConcurrentHashMap<>();
    private final Map<UUID, Long> staticRegionRequestIds = new ConcurrentHashMap<>();
    private final Map<UUID, Long> selectionRequestIds = new ConcurrentHashMap<>();
    private final Map<UUID, NearbySession> nearbySessions = new ConcurrentHashMap<>();
    private final Set<UUID> actionBarActive = ConcurrentHashMap.newKeySet();
    private static final float PARTICLE_SIZE_REGION = 2.5f;
    private static final float PARTICLE_SIZE_SELECTION = 2.0f;
    private static final float PARTICLE_SIZE_NEARBY = 1.5f;
    private BukkitTask globalPermanentTask;
    private BukkitTask globalNearbyTask;
    private volatile Material wandItem;

    public VisualizerManager(RegionVisionPlugin plugin) {
        this.plugin = plugin;
        this.startGlobalPermanentTask();
        this.startGlobalNearbyTask();
    }

    private void startGlobalPermanentTask() {
        this.globalPermanentTask = Bukkit.getScheduler().runTaskTimer(this.plugin, () -> {
            PermanentRegionManager manager = this.plugin.getPermanentRegionManager();
            if (manager == null) {
                return;
            }
            for (PermanentRegionManager.RegionSettings settings : manager.getAllRegions()) {
                if (!settings.showParticles) {
                    continue;
                }
                List<Location> points = manager.getCachedGeometry(settings.regionId);
                if (points == null || points.isEmpty()) {
                    continue;
                }
                Particle.DustOptions options = new Particle.DustOptions(settings.color, PARTICLE_SIZE_REGION);
                World world = Bukkit.getWorld(settings.worldName);
                if (world == null) {
                    continue;
                }
                for (Player player : world.getPlayers()) {
                    if (points.get(0).distanceSquared(player.getLocation()) >= (double) settings.viewDistance * settings.viewDistance) {
                        continue;
                    }
                    for (Location loc : points) {
                        player.spawnParticle(Particle.DUST, loc, 1, options);
                    }
                }
            }
        }, 20L, 10L);
    }

    private void startGlobalNearbyTask() {
        int period = Math.max(1, this.plugin.getConfig().getInt("near.render-ticks", 10));
        this.globalNearbyTask = Bukkit.getScheduler().runTaskTimer(this.plugin, this::tickNearby, 20L, period);
    }

    public void showRegion(Player player, ProtectedRegion region) {
        this.clearPlayerParticles(player);
        long requestId = System.nanoTime();
        this.staticRegionRequestIds.put(player.getUniqueId(), requestId);
        boolean own = this.plugin.getWorldGuardUtil().isMemberOrOwner(player, region);
        Color color = own ? this.getColor("allowed") : this.getColor("denied");
        double density = this.plugin.getConfig().getDouble("visualizer.particle-density", 0.25);
        // Copy WorldGuard bounds on the main thread before going async.
        Vector min = new Vector(region.getMinimumPoint().getX(), region.getMinimumPoint().getY(), region.getMinimumPoint().getZ());
        Vector max = new Vector(region.getMaximumPoint().getX(), region.getMaximumPoint().getY(), region.getMaximumPoint().getZ());
        World world = player.getWorld();
        Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> {
            List<Location> points = GeometryUtil.getCuboidWireframe(world, min, max, density);
            Bukkit.getScheduler().runTask(this.plugin, () -> {
                if (!player.isOnline()) {
                    return;
                }
                if (this.staticRegionRequestIds.getOrDefault(player.getUniqueId(), -1L) != requestId) {
                    return;
                }
                BukkitTask task = Bukkit.getScheduler().runTaskTimer(this.plugin, () -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    Particle.DustOptions dustOptions = new Particle.DustOptions(color, PARTICLE_SIZE_REGION);
                    for (Location loc : points) {
                        player.spawnParticle(Particle.DUST, loc, 1, dustOptions);
                    }
                }, 0L, 10L);
                this.activeTasks.put(player.getUniqueId(), task);
                long duration = this.plugin.getConfig().getLong("visualizer.duration", 15L) * 20L;
                Bukkit.getScheduler().runTaskLater(this.plugin, () -> {
                    if (this.activeTasks.get(player.getUniqueId()) == task) {
                        task.cancel();
                        this.activeTasks.remove(player.getUniqueId());
                    }
                }, duration);
            });
        });
    }

    public void updateSelectionVisualization(Player player) {
        if (!this.plugin.hasWorldEdit() || !this.plugin.getConfig().getBoolean("selection.enabled", false)) {
            return;
        }
        BukkitTask old = this.activeSelectionTasks.remove(player.getUniqueId());
        if (old != null) {
            old.cancel();
        }
        long requestId = System.nanoTime();
        this.selectionRequestIds.put(player.getUniqueId(), requestId);
        Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> {
            try {
                LocalSession session = WorldEdit.getInstance().getSessionManager().get(BukkitAdapter.adapt(player));
                if (session == null) {
                    return;
                }
                Region selection = session.getSelection(session.getSelectionWorld());
                if (selection == null || selection.getArea() < 2) {
                    return;
                }
                Vector min = new Vector(selection.getMinimumPoint().getX(), selection.getMinimumPoint().getY(), selection.getMinimumPoint().getZ());
                Vector max = new Vector(selection.getMaximumPoint().getX(), selection.getMaximumPoint().getY(), selection.getMaximumPoint().getZ());
                double density = this.plugin.getConfig().getDouble("visualizer.particle-density", 0.25);
                World world = player.getWorld();
                List<Location> points = GeometryUtil.getCuboidWireframe(world, min, max, density);
                Color color = this.getColor("selection");
                Bukkit.getScheduler().runTask(this.plugin, () -> {
                    if (!player.isOnline()) {
                        return;
                    }
                    if (this.selectionRequestIds.getOrDefault(player.getUniqueId(), -1L) != requestId) {
                        return;
                    }
                    BukkitTask task = Bukkit.getScheduler().runTaskTimer(this.plugin, () -> {
                        if (!player.isOnline()) {
                            BukkitTask t = this.activeSelectionTasks.remove(player.getUniqueId());
                            if (t != null) {
                                t.cancel();
                            }
                            return;
                        }
                        if (!this.isHoldingWand(player)) {
                            return;
                        }
                        Particle.DustOptions dustOptions = new Particle.DustOptions(color, PARTICLE_SIZE_SELECTION);
                        for (Location loc : points) {
                            player.spawnParticle(Particle.DUST, loc, 1, dustOptions);
                        }
                    }, 0L, 10L);
                    this.activeSelectionTasks.put(player.getUniqueId(), task);
                });
            } catch (IncompleteRegionException ignored) {
            }
        });
    }

    // ---- Nearby regions overlay (automatic with the WorldEdit wand, manual via /rv near) ----

    public boolean isHoldingWand(Player player) {
        if (!this.plugin.hasWorldEdit()) {
            return false;
        }
        Material wand = this.wandItem;
        if (wand == null) {
            wand = this.resolveWandItem();
            this.wandItem = wand;
        }
        PlayerInventory inventory = player.getInventory();
        return inventory.getItemInMainHand().getType() == wand || inventory.getItemInOffHand().getType() == wand;
    }

    private Material resolveWandItem() {
        try {
            Plugin we = Bukkit.getPluginManager().getPlugin("WorldEdit");
            if (we instanceof WorldEditPlugin && ((WorldEditPlugin) we).getLocalConfiguration() != null) {
                String raw = ((WorldEditPlugin) we).getLocalConfiguration().wandItem;
                if (raw != null) {
                    int colon = raw.indexOf(':');
                    if (colon >= 0) {
                        raw = raw.substring(colon + 1);
                    }
                    Material material = Material.matchMaterial(raw);
                    if (material != null && material != Material.AIR) {
                        return material;
                    }
                }
            }
        } catch (Throwable ignored) {
            // fall back to the default wand below
        }
        return Material.WOODEN_AXE;
    }

    public int clampNearRadius(int radius) {
        int max = Math.max(1, this.plugin.getConfig().getInt("visualizer.max-near-radius", 100));
        return Math.max(1, Math.min(radius, max));
    }

    public void activateManualNearby(Player player, int radius) {
        NearbySession session = this.nearbySessions.computeIfAbsent(player.getUniqueId(), uuid -> new NearbySession());
        session.radius = this.clampNearRadius(radius);
        long duration = Math.max(1L, this.plugin.getConfig().getLong("visualizer.duration", 15L));
        session.manualUntil = System.currentTimeMillis() + duration * 1000L;
        session.suppressed = false;
        session.forceList = true;
        session.nextRefreshAt = 0L;
    }

    private void tickNearby() {
        if (!this.plugin.hasWorldGuard()) {
            return;
        }
        boolean autoWand = this.plugin.getConfig().getBoolean("near.auto-wand", true);
        int defaultRadius = this.clampNearRadius(this.plugin.getConfig().getInt("near.radius", 30));
        int maxRegions = Math.max(1, this.plugin.getConfig().getInt("near.max-regions", 15));
        long refreshMs = Math.max(1L, this.plugin.getConfig().getLong("near.refresh-ticks", 20L)) * 50L;
        double verticalRange = Math.max(1.0, this.plugin.getConfig().getDouble("near.vertical-range", 32.0));
        double step = this.plugin.getConfig().getDouble("near.particle-density", 0.75);
        boolean actionBarEnabled = this.plugin.getConfig().getBoolean("near.action-bar", true);
        long now = System.currentTimeMillis();

        for (Player player : Bukkit.getOnlinePlayers()) {
            UUID uuid = player.getUniqueId();
            NearbySession session = this.nearbySessions.get(uuid);
            boolean holdingWand = this.plugin.hasWorldEdit() && this.isHoldingWand(player);
            boolean hasPermission = player.hasPermission("regionvision.near");
            if (actionBarEnabled && hasPermission && holdingWand) {
                this.showActionBar(player);
                this.actionBarActive.add(uuid);
            } else if (this.actionBarActive.remove(uuid)) {
                player.sendActionBar(Component.empty());
            }
            if (session != null) {
                if (session.suppressed) {
                    // /rv clear while the wand is held: stay hidden until the wand is put away.
                    if (!holdingWand) {
                        this.nearbySessions.remove(uuid, session);
                    }
                    continue;
                }
                if (session.manualUntil > 0L && now >= session.manualUntil) {
                    session.manualUntil = 0L;
                }
            }
            boolean autoActive = autoWand && hasPermission && holdingWand;
            boolean manualActive = session != null && session.manualUntil > now;
            if (!autoActive && !manualActive) {
                if (session != null) {
                    this.nearbySessions.remove(uuid, session);
                }
                continue;
            }
            if (!hasPermission || !this.plugin.hasWorldGuard()) {
                this.nearbySessions.remove(uuid, session);
                continue;
            }
            if (session == null) {
                session = new NearbySession();
                session.radius = defaultRadius;
                session.forceList = true;
                this.nearbySessions.put(uuid, session);
            } else if (!manualActive && session.radius != defaultRadius) {
                session.radius = defaultRadius;
                session.nextRefreshAt = 0L;
            }
            this.updateNearbySession(player, session, now, refreshMs, maxRegions, verticalRange, step);
        }
        this.nearbySessions.keySet().removeIf(uuid -> Bukkit.getPlayer(uuid) == null);
        this.actionBarActive.removeIf(uuid -> Bukkit.getPlayer(uuid) == null);
    }

    private void showActionBar(Player player) {
        ProtectedRegion region = this.plugin.getWorldGuardUtil().getPhysicalRegionAt(player.getLocation());
        Component message;
        if (region == null) {
            message = this.parse(this.plugin.getConfig().getString("messages.actionbar-free", "<gray>Территория <green>свободна</green>"));
        } else {
            String template = this.plugin.getConfig().getString("messages.actionbar-region", "<gray>Приват: <aqua>%region%</aqua> <dark_gray>|</dark_gray> <gray>Хозяин: <yellow>%owners%</yellow>");
            message = this.parse(template
                    .replace("%region%", region.getId())
                    .replace("%owners%", this.plugin.getWorldGuardUtil().getOwnersString(region)));
        }
        player.sendActionBar(message);
    }

    private void updateNearbySession(Player player, NearbySession session, long now, long refreshMs, int maxRegions, double verticalRange, double step) {
        Location loc = player.getLocation();
        String worldName = loc.getWorld().getName();
        boolean movedBlock = !worldName.equals(session.worldName)
                || loc.getBlockX() != session.lastBlockX
                || loc.getBlockY() != session.lastBlockY
                || loc.getBlockZ() != session.lastBlockZ;
        if (movedBlock || now >= session.nextRefreshAt) {
            session.worldName = worldName;
            session.lastBlockX = loc.getBlockX();
            session.lastBlockY = loc.getBlockY();
            session.lastBlockZ = loc.getBlockZ();
            session.nextRefreshAt = now + refreshMs;
            List<ProtectedRegion> found = this.plugin.getWorldGuardUtil().getRegionsNear(loc, session.radius, maxRegions);
            List<RegionShape> shapes = new ArrayList<>(found.size());
            StringBuilder signature = new StringBuilder();
            for (ProtectedRegion region : found) {
                boolean own = this.plugin.getWorldGuardUtil().isMemberOrOwner(player, region);
                shapes.add(toShape(region, own));
                signature.append(region.getId()).append(own ? ":1:" : ":0:")
                        .append(region.getMinimumPoint().getX()).append(',').append(region.getMinimumPoint().getY()).append(',').append(region.getMinimumPoint().getZ()).append(',')
                        .append(region.getMaximumPoint().getX()).append(',').append(region.getMaximumPoint().getY()).append(',').append(region.getMaximumPoint().getZ()).append(';');
            }
            boolean changed = !signature.toString().equals(session.signature);
            session.shapes = shapes;
            session.signature = signature.toString();
            if (changed || movedBlock) {
                session.dirty = true;
            }
            if (session.forceList || changed) {
                if (session.lastListAt == 0L || now - session.lastListAt >= 3000L) {
                    session.forceList = false;
                    this.sendNearbyList(player, session, found, loc, now);
                } else {
                    session.forceList = true;
                }
            }
        }
        if (session.dirty) {
            session.dirty = false;
            long request = ++session.buildRequest;
            List<RegionShape> snapshot = session.shapes;
            World world = loc.getWorld();
            double px = loc.getX();
            double py = loc.getY();
            double pz = loc.getZ();
            double radius = session.radius;
            UUID uuid = player.getUniqueId();
            Bukkit.getScheduler().runTaskAsynchronously(this.plugin, () -> {
                List<Location> own = new ArrayList<>();
                List<Location> foreign = new ArrayList<>();
                for (RegionShape shape : snapshot) {
                    GeometryUtil.addNearbyPoints(shape.own() ? own : foreign, world, shape, px, py, pz, radius, verticalRange, step);
                }
                Bukkit.getScheduler().runTask(this.plugin, () -> {
                    NearbySession current = this.nearbySessions.get(uuid);
                    if (current != session || current.buildRequest != request) {
                        return;
                    }
                    current.ownPoints = own;
                    current.foreignPoints = foreign;
                    Player online = Bukkit.getPlayer(uuid);
                    if (online != null && online.isOnline()) {
                        this.renderNearby(online, current);
                    }
                });
            });
        }
        this.renderNearby(player, session);
    }

    private void renderNearby(Player player, NearbySession session) {
        if (!session.ownPoints.isEmpty()) {
            Particle.DustOptions dust = new Particle.DustOptions(this.getColor("allowed"), PARTICLE_SIZE_NEARBY);
            for (Location point : session.ownPoints) {
                player.spawnParticle(Particle.DUST, point, 1, dust);
            }
        }
        if (!session.foreignPoints.isEmpty()) {
            Particle.DustOptions dust = new Particle.DustOptions(this.getColor("denied"), PARTICLE_SIZE_NEARBY);
            for (Location point : session.foreignPoints) {
                player.spawnParticle(Particle.DUST, point, 1, dust);
            }
        }
    }

    private void sendNearbyList(Player player, NearbySession session, List<ProtectedRegion> found, Location loc, long now) {
        session.lastListAt = now;
        if (found.isEmpty()) {
            // The territory action bar already reports a free area; avoid overwriting it with a second action bar.
            if (!this.plugin.getConfig().getBoolean("near.action-bar", true) || session.manualUntil > now) {
                player.sendMessage(this.parse(this.plugin.getConfig().getString("messages.near-none", "<gray>[RegionVision] <yellow>Рядом приватов не найдено.")));
            }
            return;
        }
        String header = this.plugin.getConfig().getString("messages.near-header", "<gray>[RegionVision] <green>Рядом приватов: <white>%count% <gray>(радиус %radius%)");
        player.sendMessage(this.parse(header.replace("%count%", String.valueOf(found.size())).replace("%radius%", String.valueOf(session.radius))));
        String line = this.plugin.getConfig().getString("messages.near-line", "  <gray>-</gray> %name% <gray>| владелец: <yellow>%owners%</yellow> <gray>| ~%distance% м");
        for (ProtectedRegion region : found) {
            boolean own = this.plugin.getWorldGuardUtil().isMemberOrOwner(player, region);
            String name = (own ? "<green>" : "<red>") + region.getId() + (own ? "</green>" : "</red>");
            String owners = this.plugin.getWorldGuardUtil().getOwnersString(region);
            int distance = (int) Math.round(WorldGuardUtil.distanceXZ(region, loc.getX(), loc.getZ()));
            player.sendMessage(this.parse(line.replace("%name%", name).replace("%owners%", owners).replace("%distance%", String.valueOf(distance))));
        }
    }

    private static RegionShape toShape(ProtectedRegion region, boolean own) {
        double minX = region.getMinimumPoint().getX();
        double minY = region.getMinimumPoint().getY();
        double minZ = region.getMinimumPoint().getZ();
        double maxX = region.getMaximumPoint().getX();
        double maxY = region.getMaximumPoint().getY();
        double maxZ = region.getMaximumPoint().getZ();
        double[] outline = null;
        if (region instanceof ProtectedPolygonalRegion) {
            List<BlockVector2> points = region.getPoints();
            outline = new double[points.size() * 2];
            for (int i = 0; i < points.size(); i++) {
                outline[i * 2] = points.get(i).getX();
                outline[i * 2 + 1] = points.get(i).getZ();
            }
        }
        return new RegionShape(own, minX, minY, minZ, maxX, maxY, maxZ, outline);
    }

    private Component parse(String msg) {
        if (msg == null) {
            return Component.empty();
        }
        return MiniMessage.miniMessage().deserialize(msg);
    }

    public void clearPlayerParticles(Player player) {
        BukkitTask task = this.activeTasks.remove(player.getUniqueId());
        if (task != null) {
            task.cancel();
        }
        this.staticRegionRequestIds.remove(player.getUniqueId());
    }

    public void clearAllParticlesForPlayer(Player player) {
        this.clearPlayerParticles(player);
        BukkitTask selectionTask = this.activeSelectionTasks.remove(player.getUniqueId());
        if (selectionTask != null) {
            selectionTask.cancel();
        }
        this.selectionRequestIds.remove(player.getUniqueId());
        NearbySession session = this.nearbySessions.get(player.getUniqueId());
        if (session != null) {
            session.manualUntil = 0L;
            session.forceList = false;
            session.dirty = false;
            session.buildRequest++;
            session.ownPoints = Collections.emptyList();
            session.foreignPoints = Collections.emptyList();
            if (!this.isHoldingWand(player) || !this.plugin.getConfig().getBoolean("near.auto-wand", true)) {
                this.nearbySessions.remove(player.getUniqueId(), session);
            } else {
                // Keep hidden until the wand is unequipped so auto mode does not immediately redraw.
                session.suppressed = true;
            }
        }
    }

    public void stopAll() {
        if (this.globalPermanentTask != null) {
            this.globalPermanentTask.cancel();
        }
        if (this.globalNearbyTask != null) {
            this.globalNearbyTask.cancel();
        }
        this.activeTasks.values().forEach(BukkitTask::cancel);
        this.activeSelectionTasks.values().forEach(BukkitTask::cancel);
        this.activeTasks.clear();
        this.activeSelectionTasks.clear();
        this.staticRegionRequestIds.clear();
        this.selectionRequestIds.clear();
        this.nearbySessions.clear();
        for (UUID uuid : this.actionBarActive) {
            Player player = Bukkit.getPlayer(uuid);
            if (player != null) {
                player.sendActionBar(Component.empty());
            }
        }
        this.actionBarActive.clear();
    }

    private Color getColor(String key) {
        int r = this.plugin.getConfig().getInt("colors." + key + ".r");
        int g = this.plugin.getConfig().getInt("colors." + key + ".g");
        int b = this.plugin.getConfig().getInt("colors." + key + ".b");
        return Color.fromRGB(r, g, b);
    }

    private static final class NearbySession {
        int radius;
        long manualUntil;
        boolean suppressed;
        boolean forceList;
        String worldName = "";
        int lastBlockX;
        int lastBlockY;
        int lastBlockZ;
        long nextRefreshAt;
        List<RegionShape> shapes = Collections.emptyList();
        List<Location> ownPoints = Collections.emptyList();
        List<Location> foreignPoints = Collections.emptyList();
        String signature = "";
        long lastListAt;
        long buildRequest;
        boolean dirty;
    }
}
