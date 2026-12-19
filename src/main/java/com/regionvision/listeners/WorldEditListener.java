package com.regionvision.listeners;

import com.regionvision.RegionVisionPlugin;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.persistence.PersistentDataType;

public class WorldEditListener implements Listener {
    private final RegionVisionPlugin plugin;
    private final NamespacedKey toggleKey;

    public WorldEditListener(RegionVisionPlugin plugin) {
        this.plugin = plugin;
        this.toggleKey = new NamespacedKey(plugin, "selection_visual_enabled");
    }

    @EventHandler
    public void onWandInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.LEFT_CLICK_BLOCK && event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Player player = event.getPlayer();
        if (!this.plugin.getConfig().getBoolean("selection.enabled", false)) {
            return;
        }
        if (!this.isToggledOn(player)) {
            return;
        }
        if (!player.hasPermission("worldedit.selection.pos")) {
            return;
        }
        this.plugin.getServer().getScheduler().runTaskLater(this.plugin, () -> this.plugin.getVisualizerManager().updateSelectionVisualization(player), 2L);
    }

    public boolean isToggledOn(Player player) {
        Byte value = player.getPersistentDataContainer().get(this.toggleKey, PersistentDataType.BYTE);
        return value == null || value == 1;
    }

    public void setToggle(Player player, boolean state) {
        player.getPersistentDataContainer().set(this.toggleKey, PersistentDataType.BYTE, (byte) (state ? 1 : 0));
    }
}
