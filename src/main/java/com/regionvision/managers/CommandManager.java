package com.regionvision.managers;

import com.regionvision.RegionVisionPlugin;
import com.regionvision.listeners.WorldEditListener;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Color;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.util.StringUtil;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class CommandManager implements CommandExecutor, TabCompleter {
    private final RegionVisionPlugin plugin;
    private final List<String> colorNames = Arrays.asList("WHITE", "SILVER", "GRAY", "BLACK", "RED", "MAROON", "YELLOW", "OLIVE", "LIME", "GREEN", "AQUA", "TEAL", "BLUE", "NAVY", "FUCHSIA", "PURPLE", "ORANGE");

    public CommandManager(RegionVisionPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command is for players only.");
            return true;
        }
        if (args.length == 0) {
            this.sendHelp(player);
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "show" -> this.handleShow(player);
            case "clear" -> this.handleClear(player);
            case "toggle" -> this.handleToggle(player, args);
            case "info" -> this.handleInfo(player, args);
            case "view" -> this.handleView(player, args);
            case "near" -> this.handleNear(player, args);
            case "perm" -> this.handlePerm(player, args);
            case "reload" -> this.handleReload(player);
            default -> this.sendHelp(player);
        }
        return true;
    }

    @Override
    @Nullable
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player player)) {
            return Collections.emptyList();
        }
        ArrayList<String> completions = new ArrayList<>();
        if (args.length == 1) {
            String[] subCommands = {"show", "clear", "toggle", "info", "view", "near", "perm", "reload"};
            StringUtil.copyPartialMatches(args[0], Arrays.asList(subCommands), completions);
        } else if (args.length == 2) {
            switch (args[0].toLowerCase()) {
                case "toggle" -> StringUtil.copyPartialMatches(args[1], List.of("selection"), completions);
                case "info", "view" -> {
                    Set<String> regions = this.plugin.getWorldGuardUtil().getRegionNames(player.getWorld());
                    StringUtil.copyPartialMatches(args[1], regions, completions);
                }
                case "perm" -> {
                    String[] permActions = {"add", "remove", "color", "density", "distance", "message", "particles"};
                    StringUtil.copyPartialMatches(args[1], Arrays.asList(permActions), completions);
                }
            }
        } else if (args.length == 3) {
            if (args[0].equalsIgnoreCase("perm")) {
                Set<String> regions = this.plugin.getWorldGuardUtil().getRegionNames(player.getWorld());
                StringUtil.copyPartialMatches(args[2], regions, completions);
            }
        } else if (args.length == 4 && args[0].equalsIgnoreCase("perm")) {
            if (args[1].equalsIgnoreCase("message")) {
                StringUtil.copyPartialMatches(args[3], List.of("ACTION_BAR", "BOSS_BAR", "TITLE", "NONE"), completions);
            } else if (args[1].equalsIgnoreCase("color")) {
                StringUtil.copyPartialMatches(args[3].toUpperCase(), this.colorNames, completions);
            } else if (args[1].equalsIgnoreCase("particles")) {
                StringUtil.copyPartialMatches(args[3], List.of("true", "false"), completions);
            }
        }
        Collections.sort(completions);
        return completions;
    }

    private void handlePerm(Player player, String[] args) {
        if (!player.hasPermission("regionvision.admin")) {
            player.sendMessage(this.parse(this.plugin.getConfig().getString("messages.no-permission")));
            return;
        }
        if (args.length < 3) {
            player.sendMessage(this.parse("<red>Usage: /rv perm <add|remove|color|density|distance|message|particles> <region> ..."));
            return;
        }
        String action = args[1].toLowerCase();
        String regionName = args[2];
        PermanentRegionManager pm = this.plugin.getPermanentRegionManager();
        switch (action) {
            case "add" -> {
                ProtectedRegion region = this.plugin.getWorldGuardUtil().getRegionByName(player.getWorld(), regionName);
                if (region == null) {
                    player.sendMessage(this.parse("<red>Region not found in your current world."));
                    return;
                }
                pm.addRegion(region, player.getWorld());
                player.sendMessage(this.parse("<green>Region <white>" + regionName + "<green> is now permanently visible!"));
            }
            case "remove" -> {
                if (!pm.isPermanent(regionName)) {
                    player.sendMessage(this.parse("<red>That region is not marked as permanent."));
                    return;
                }
                pm.removeRegion(regionName);
                player.sendMessage(this.parse("<green>Region removed from permanent view."));
            }
            case "color" -> {
                if (args.length == 4) {
                    Color c = this.getColorByName(args[3]);
                    if (c != null) {
                        pm.updateColor(regionName, c.getRed(), c.getGreen(), c.getBlue());
                        player.sendMessage(this.parse("<green>Color updated to " + args[3].toUpperCase() + "!"));
                        return;
                    }
                    player.sendMessage(this.parse("<red>Invalid color name. Use TAB to see options or use RGB."));
                    return;
                }
                if (args.length < 6) {
                    player.sendMessage(this.parse("<red>Usage: /rv perm color <region> <NAME> OR <r> <g> <b>"));
                    return;
                }
                try {
                    int r = Integer.parseInt(args[3]);
                    int g = Integer.parseInt(args[4]);
                    int b = Integer.parseInt(args[5]);
                    pm.updateColor(regionName, r, g, b);
                    player.sendMessage(this.parse("<green>Color updated!"));
                } catch (NumberFormatException e) {
                    player.sendMessage(this.parse("<red>RGB values must be integers (0-255)."));
                }
            }
            case "density" -> {
                if (args.length < 4) {
                    player.sendMessage(this.parse("<red>Usage: /rv perm density <region> <0.1-1.0>"));
                    return;
                }
                try {
                    double d = Double.parseDouble(args[3]);
                    pm.updateDensity(regionName, d);
                    player.sendMessage(this.parse("<green>Density updated!"));
                } catch (NumberFormatException e) {
                    player.sendMessage(this.parse("<red>Density must be a number (0.1 - 1.0)."));
                }
            }
            case "distance" -> {
                if (args.length < 4) {
                    player.sendMessage(this.parse("<red>Usage: /rv perm distance <region> <blocks>"));
                    return;
                }
                try {
                    int dist = Integer.parseInt(args[3]);
                    pm.updateViewDistance(regionName, dist);
                    player.sendMessage(this.parse("<green>View distance updated!"));
                } catch (NumberFormatException e) {
                    player.sendMessage(this.parse("<red>Distance must be a number."));
                }
            }
            case "message" -> {
                if (args.length < 5) {
                    player.sendMessage(this.parse("<red>Usage: /rv perm message <region> <ACTION_BAR|BOSS_BAR|TITLE|NONE> <text...>"));
                    return;
                }
                String type = args[3].toUpperCase();
                String message = String.join(" ", Arrays.copyOfRange(args, 4, args.length));
                if (!List.of("ACTION_BAR", "BOSS_BAR", "TITLE", "NONE").contains(type)) {
                    player.sendMessage(this.parse("<red>Invalid type. Use ACTION_BAR, BOSS_BAR, TITLE, or NONE."));
                    return;
                }
                pm.updateNotification(regionName, type, message);
                player.sendMessage(this.parse("<green>Region entry notification updated!"));
            }
            case "particles" -> {
                if (args.length < 4) {
                    player.sendMessage(this.parse("<red>Usage: /rv perm particles <region> <true|false>"));
                    return;
                }
                boolean state = Boolean.parseBoolean(args[3]);
                pm.updateParticles(regionName, state);
                String status = state ? "<green>enabled" : "<red>disabled";
                player.sendMessage(this.parse("<green>Particles for region <white>" + regionName + "<green> are now " + status + "."));
            }
            default -> player.sendMessage(this.parse("<red>Unknown perm command."));
        }
    }

    private void handleShow(Player player) {
        if (!player.hasPermission("regionvision.use")) {
            player.sendMessage(this.parse(this.plugin.getConfig().getString("messages.no-permission")));
            return;
        }
        if (!this.plugin.hasWorldGuard()) {
            player.sendMessage(Component.text("WorldGuard is not installed.", NamedTextColor.RED));
            return;
        }
        ProtectedRegion region = this.plugin.getWorldGuardUtil().getRegionAt(player.getLocation());
        if (region == null) {
            player.sendMessage(this.parse(this.plugin.getConfig().getString("messages.no-region-found")));
            return;
        }
        player.sendMessage(this.parse(this.plugin.getConfig().getString("messages.region-shown").replace("%region%", region.getId())));
        this.plugin.getVisualizerManager().showRegion(player, region);
    }

    private void handleClear(Player player) {
        if (!player.hasPermission("regionvision.use")) {
            return;
        }
        this.plugin.getVisualizerManager().clearAllParticlesForPlayer(player);
        player.sendMessage(this.parse(this.plugin.getConfig().getString("messages.prefix") + "Visualizations cleared."));
    }

    private void handleToggle(Player player, String[] args) {
        if (!player.hasPermission("regionvision.toggle")) {
            player.sendMessage(this.parse(this.plugin.getConfig().getString("messages.no-permission")));
            return;
        }
        if (args.length > 1 && args[1].equalsIgnoreCase("selection")) {
            if (!this.plugin.getConfig().getBoolean("selection.enabled", false)) {
                player.sendMessage(this.parse("<yellow>Selection visualization in RegionVision is disabled in config (another plugin draws it)."));
                return;
            }
            WorldEditListener listener = new WorldEditListener(this.plugin);
            boolean current = listener.isToggledOn(player);
            listener.setToggle(player, !current);
            String msg = !current ? "messages.selection-enabled" : "messages.selection-disabled";
            player.sendMessage(this.parse(this.plugin.getConfig().getString(msg)));
            if (current) {
                this.plugin.getVisualizerManager().clearAllParticlesForPlayer(player);
            }
        } else {
            player.sendMessage(Component.text("Usage: /rv toggle selection", NamedTextColor.RED));
        }
    }

    private void handleInfo(Player player, String[] args) {
        if (!player.hasPermission("regionvision.info")) {
            return;
        }
        ProtectedRegion region = args.length > 1
                ? this.plugin.getWorldGuardUtil().getRegionByName(player.getWorld(), args[1])
                : this.plugin.getWorldGuardUtil().getRegionAt(player.getLocation());
        if (region == null) {
            player.sendMessage(this.parse(this.plugin.getConfig().getString("messages.no-region-found")));
            return;
        }
        player.sendMessage(Component.text("-------------------------", NamedTextColor.DARK_GRAY));
        player.sendMessage(this.parse("<green>Region: <white>" + region.getId()));
        player.sendMessage(this.parse("<green>Owners: <gray>" + region.getOwners().toPlayersString()));
        player.sendMessage(this.parse("<green>Members: <gray>" + region.getMembers().toPlayersString()));
        player.sendMessage(this.parse("<green>Priority: <gray>" + region.getPriority()));
        player.sendMessage(Component.text("-------------------------", NamedTextColor.DARK_GRAY));
    }

    private void handleView(Player player, String[] args) {
        if (!player.hasPermission("regionvision.view.remote")) {
            return;
        }
        if (args.length < 2) {
            player.sendMessage(Component.text("Usage: /rv view <region_name>", NamedTextColor.RED));
            return;
        }
        ProtectedRegion region = this.plugin.getWorldGuardUtil().getRegionByName(player.getWorld(), args[1]);
        if (region == null) {
            player.sendMessage(this.parse(this.plugin.getConfig().getString("messages.no-region-found")));
            return;
        }
        this.plugin.getVisualizerManager().showRegion(player, region);
        player.sendMessage(this.parse(this.plugin.getConfig().getString("messages.region-shown").replace("%region%", region.getId())));
    }

    private void handleNear(Player player, String[] args) {
        if (!player.hasPermission("regionvision.near")) {
            player.sendMessage(this.parse(this.plugin.getConfig().getString("messages.no-permission")));
            return;
        }
        if (!this.plugin.hasWorldGuard()) {
            player.sendMessage(Component.text("WorldGuard is not installed.", NamedTextColor.RED));
            return;
        }
        int radius = this.plugin.getConfig().getInt("near.radius", 30);
        if (args.length > 1) {
            try {
                radius = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                player.sendMessage(Component.text("Invalid radius.", NamedTextColor.RED));
                return;
            }
        }
        this.plugin.getVisualizerManager().activateManualNearby(player, radius);
    }

    private void handleReload(Player player) {
        if (!player.hasPermission("regionvision.admin")) {
            return;
        }
        this.plugin.reloadConfig();
        player.sendMessage(this.parse(this.plugin.getConfig().getString("messages.reloaded")));
    }

    private void sendHelp(Player player) {
        player.sendMessage(this.parse("<gold>--- RegionVision Help ---"));
        player.sendMessage(this.parse("<yellow>/rv show <gray>- Show region you are standing in"));
        player.sendMessage(this.parse("<yellow>/rv clear <gray>- Clear particles"));
        player.sendMessage(this.parse("<yellow>/rv near [radius] <gray>- Show all nearby regions (automatic while holding the WorldEdit wand)"));
        player.sendMessage(this.parse("<yellow>/rv perm add <name> <gray>- Make region permanently visible"));
        player.sendMessage(this.parse("<yellow>/rv perm color <name> <NAME|RGB> <gray>- Set custom color"));
        player.sendMessage(this.parse("<yellow>/rv perm density <name> <0.1-1.0> <gray>- Set particle density"));
        player.sendMessage(this.parse("<yellow>/rv perm message <name> <TYPE> <text> <gray>- Set entry notification"));
        player.sendMessage(this.parse("<yellow>/rv perm particles <name> <true|false> <gray>- Toggle particles"));
        player.sendMessage(this.parse("<yellow>/rv info [name] <gray>- Region info"));
        if (this.plugin.getConfig().getBoolean("selection.enabled", false)) {
            player.sendMessage(this.parse("<yellow>/rv toggle selection <gray>- Toggle WE visualizer"));
        }
    }

    private Component parse(String msg) {
        if (msg == null) {
            return Component.empty();
        }
        return MiniMessage.miniMessage().deserialize(msg);
    }

    private Color getColorByName(String name) {
        return switch (name.toUpperCase()) {
            case "RED" -> Color.RED;
            case "BLUE" -> Color.BLUE;
            case "GREEN" -> Color.GREEN;
            case "YELLOW" -> Color.YELLOW;
            case "AQUA" -> Color.AQUA;
            case "WHITE" -> Color.WHITE;
            case "BLACK" -> Color.BLACK;
            case "GRAY" -> Color.GRAY;
            case "PURPLE" -> Color.PURPLE;
            case "ORANGE" -> Color.ORANGE;
            case "LIME" -> Color.LIME;
            case "MAROON" -> Color.MAROON;
            case "NAVY" -> Color.NAVY;
            case "OLIVE" -> Color.OLIVE;
            case "TEAL" -> Color.TEAL;
            case "FUCHSIA" -> Color.FUCHSIA;
            case "SILVER" -> Color.SILVER;
            default -> null;
        };
    }
}
