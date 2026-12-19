package com.regionvision;

import com.regionvision.listeners.RegionEnterListener;
import com.regionvision.listeners.WorldEditListener;
import com.regionvision.managers.CommandManager;
import com.regionvision.managers.PermanentRegionManager;
import com.regionvision.managers.VisualizerManager;
import com.regionvision.utils.WorldGuardUtil;
import org.bstats.bukkit.Metrics;
import org.bukkit.plugin.java.JavaPlugin;

public class RegionVisionPlugin extends JavaPlugin {
    private static RegionVisionPlugin instance;
    private VisualizerManager visualizerManager;
    private PermanentRegionManager permanentRegionManager;
    private WorldGuardUtil worldGuardUtil;
    private boolean hasWorldGuard = false;
    private boolean hasWorldEdit = false;

    @Override
    public void onEnable() {
        instance = this;
        this.saveDefaultConfig();
        int pluginId = 28269;
        new Metrics(this, pluginId);
        if (this.getServer().getPluginManager().getPlugin("WorldGuard") != null) {
            this.hasWorldGuard = true;
            this.worldGuardUtil = new WorldGuardUtil(this);
            this.getLogger().info("Hooked into WorldGuard!");
        } else {
            this.getLogger().warning("WorldGuard not found! Region features disabled.");
        }
        if (this.getServer().getPluginManager().getPlugin("WorldEdit") != null) {
            this.hasWorldEdit = true;
            this.getLogger().info("Hooked into WorldEdit!");
        } else {
            this.getLogger().warning("WorldEdit not found! Selection features disabled.");
        }
        this.permanentRegionManager = new PermanentRegionManager(this);
        this.visualizerManager = new VisualizerManager(this);
        CommandManager commandManager = new CommandManager(this);
        this.getCommand("regionvision").setExecutor(commandManager);
        this.getCommand("regionvision").setTabCompleter(commandManager);
        if (this.hasWorldEdit) {
            this.getServer().getPluginManager().registerEvents(new WorldEditListener(this), this);
        }
        this.getServer().getPluginManager().registerEvents(new RegionEnterListener(this), this);
    }

    @Override
    public void onDisable() {
        if (this.visualizerManager != null) {
            this.visualizerManager.stopAll();
        }
        instance = null;
    }

    public static RegionVisionPlugin getInstance() {
        return instance;
    }

    public VisualizerManager getVisualizerManager() {
        return this.visualizerManager;
    }

    public PermanentRegionManager getPermanentRegionManager() {
        return this.permanentRegionManager;
    }

    public WorldGuardUtil getWorldGuardUtil() {
        return this.worldGuardUtil;
    }

    public boolean hasWorldGuard() {
        return this.hasWorldGuard;
    }

    public boolean hasWorldEdit() {
        return this.hasWorldEdit;
    }
}
