package de.nurrobin.smpstats.gui;

import de.nurrobin.smpstats.SMPStats;
import de.nurrobin.smpstats.StatsRecord;
import de.nurrobin.smpstats.StatsService;
import de.nurrobin.smpstats.health.ServerHealthService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import static de.nurrobin.smpstats.gui.GuiUtils.*;

/**
 * Main menu GUI for SMPStats plugin.
 * Provides access to player stats, server health, and leaderboards.
 */
public class MainMenuGui implements InventoryGui, InventoryHolder {
    /** Slot of the back door to the server menu (last row, first column). */
    static final int SLOT_MENU_DOOR = 36;
    /** Command that returns the player to the server menu plugin. */
    static final String MENU_BACK_COMMAND = "waldcraftmenu:menu zurueck";
    private static final String MENU_PLUGIN = "WaldcraftMenu";
    private static final String TEXT_MENU_DOOR_NAME = "« Zurück";
    private static final String TEXT_MENU_DOOR_LORE_LABEL = "Zu: ";
    private static final String TEXT_MENU_DOOR_LORE_TARGET = "Menü";
    /** Colours of the door in every menu of the server: gold name, grey label, white target. */
    private static final TextColor DOOR_NAME_COLOR = TextColor.fromHexString("#F2C14E");
    private static final TextColor DOOR_LABEL_COLOR = TextColor.fromHexString("#9DA5B4");

    private final SMPStats plugin;
    private final GuiManager guiManager;
    private final Inventory inventory;
    private final StatsService statsService;
    private final ServerHealthService healthService;
    private final BooleanSupplier menuPluginActive;

    /**
     * Creates a new MainMenuGui instance.
     * Note: The inventory is empty until {@link #open(Player)} is called,
     * which initializes items based on the player's permissions.
     */
    public MainMenuGui(SMPStats plugin, GuiManager guiManager, StatsService statsService, ServerHealthService healthService) {
        this(plugin, guiManager, statsService, healthService,
                () -> Bukkit.getPluginManager().isPluginEnabled(MENU_PLUGIN));
    }

    /**
     * Same as the four-argument constructor, with an injectable check for the menu plugin
     * (the back door is only shown while it returns true).
     */
    MainMenuGui(SMPStats plugin, GuiManager guiManager, StatsService statsService, ServerHealthService healthService,
                BooleanSupplier menuPluginActive) {
        this.plugin = plugin;
        this.guiManager = guiManager;
        this.statsService = statsService;
        this.healthService = healthService;
        this.menuPluginActive = menuPluginActive;
        this.inventory = Bukkit.createInventory(this, 45, 
                Component.text("📊 ", NamedTextColor.GOLD)
                        .append(Component.text("SMPStats Menu", NamedTextColor.WHITE)));
    }

    /**
     * Initializes the inventory items based on the player's permissions.
     * Called by {@link #open(Player)} before displaying the inventory.
     */
    private void initializeItems(Player player) {
        inventory.clear();
        
        // Fill background with decorative pattern
        fillBackground();
        
        // Header info
        addHeaderInfo(player);
        
        // Main menu options
        boolean canViewStats = player.hasPermission("smpstats.gui.stats");
        boolean canViewHealth = player.hasPermission("smpstats.gui.health") || player.hasPermission("smpstats.health");
        boolean canViewLeaderboard = player.hasPermission("smpstats.gui.leaderboard");

        // My Stats - use player's head (slot 20) with enhanced preview
        Optional<StatsRecord> playerRecord = statsService.getStats(player.getUniqueId());
        
        if (playerRecord.isPresent() && canViewStats) {
            StatsRecord record = playerRecord.get();
            long hours = TimeUnit.MILLISECONDS.toHours(record.getPlaytimeMillis());
            long totalKills = record.getMobKills() + record.getPlayerKills();
            double kdRatio = record.getDeaths() > 0 ? (double) totalKills / record.getDeaths() : totalKills;
            NamedTextColor kdColor = kdRatio >= 2.0 ? NamedTextColor.GREEN : 
                                     (kdRatio >= 1.0 ? NamedTextColor.YELLOW : NamedTextColor.RED);
            
            inventory.setItem(20, createPlayerHead(player,
                    Component.text("📈 My Stats", NamedTextColor.GOLD).decorate(TextDecoration.BOLD),
                    Component.text("Your personal statistics", NamedTextColor.GRAY),
                    Component.empty(),
                    Component.text("⏱ Playtime: ", NamedTextColor.DARK_GRAY)
                            .append(Component.text(hours + " hours", NamedTextColor.WHITE)),
                    Component.text("⚔ K/D Ratio: ", NamedTextColor.DARK_GRAY)
                            .append(Component.text(String.format("%.2f", kdRatio), kdColor)),
                    Component.text("🗺 Biomes: ", NamedTextColor.DARK_GRAY)
                            .append(Component.text(record.getBiomesVisited().size() + "/64", NamedTextColor.AQUA)),
                    Component.empty(),
                    Component.text("▶ Click to view full stats", NamedTextColor.GREEN)
                            .decorate(TextDecoration.BOLD)));
        } else if (!canViewStats) {
            inventory.setItem(20, createPlayerHead(player,
                    Component.text("📈 My Stats", NamedTextColor.GRAY),
                    Component.text("Your personal statistics", NamedTextColor.DARK_GRAY),
                    Component.empty(),
                    Component.text("✖ Requires Permission", NamedTextColor.DARK_RED)));
        } else {
            inventory.setItem(20, createPlayerHead(player,
                    Component.text("📈 My Stats", NamedTextColor.GOLD).decorate(TextDecoration.BOLD),
                    Component.text("Your personal statistics", NamedTextColor.GRAY),
                    Component.empty(),
                    Component.text("No stats recorded yet", NamedTextColor.GRAY),
                    Component.text("Start playing to generate stats!", NamedTextColor.DARK_GRAY)));
        }

        // Server Health (slot 22)
        Material healthMaterial = canViewHealth ? Material.REDSTONE_BLOCK : Material.BEDROCK;
        inventory.setItem(22, createGuiItem(healthMaterial, 
                Component.text("💓 Server Health", NamedTextColor.RED).decorate(TextDecoration.BOLD),
                Component.text("View server performance metrics", NamedTextColor.GRAY),
                Component.empty(),
                Component.text("Monitor TPS, entities, and chunks", NamedTextColor.DARK_GRAY),
                Component.text("Identify performance issues", NamedTextColor.DARK_GRAY),
                Component.empty(),
                canViewHealth 
                    ? Component.text("▶ Click to view", NamedTextColor.GREEN)
                    : Component.text("✖ Requires Permission", NamedTextColor.DARK_RED)));

        // Leaderboards (slot 24)
        Material leaderboardMaterial = canViewLeaderboard ? Material.GOLD_INGOT : Material.COAL;
        inventory.setItem(24, createGuiItem(leaderboardMaterial, 
                Component.text("🏆 Leaderboards", NamedTextColor.YELLOW).decorate(TextDecoration.BOLD),
                Component.text("View top players", NamedTextColor.GRAY),
                Component.empty(),
                Component.text("Compare with other players", NamedTextColor.DARK_GRAY),
                Component.text("Multiple stat categories", NamedTextColor.DARK_GRAY),
                Component.empty(),
                canViewLeaderboard 
                    ? Component.text("▶ Click to view", NamedTextColor.GREEN)
                    : Component.text("✖ Requires Permission", NamedTextColor.DARK_RED)));

        // Admin Player Lookup (slot 31) - only visible to admins
        boolean isAdmin = player.hasPermission("smpstats.admin");
        if (isAdmin) {
            inventory.setItem(31, createGuiItem(Material.COMMAND_BLOCK,
                    Component.text("🔍 Player Lookup", NamedTextColor.GOLD).decorate(TextDecoration.BOLD),
                    Component.text("Admin: Search any player", NamedTextColor.GRAY),
                    Component.empty(),
                    Component.text("View stats of any player", NamedTextColor.DARK_GRAY),
                    Component.text("Search and sort players", NamedTextColor.DARK_GRAY),
                    Component.empty(),
                    Component.text("▶ Click to open", NamedTextColor.GREEN)));
        }

        // Quick tips at bottom
        addQuickTips();
        
        // Close button
        inventory.setItem(40, createGuiItem(Material.BARRIER,
                Component.text("✖ Close", NamedTextColor.RED),
                Component.text("Close this menu", NamedTextColor.GRAY)));

        // Back door to the server menu, only while the menu plugin is active
        if (menuPluginActive.getAsBoolean()) {
            inventory.setItem(SLOT_MENU_DOOR, createGuiItem(Material.OAK_DOOR,
                    Component.text(TEXT_MENU_DOOR_NAME, DOOR_NAME_COLOR),
                    Component.text(TEXT_MENU_DOOR_LORE_LABEL, DOOR_LABEL_COLOR)
                            .append(Component.text(TEXT_MENU_DOOR_LORE_TARGET, NamedTextColor.WHITE))));
        }
    }

    private void fillBackground() {
        ItemStack darkGlass = createBorderItem(Material.BLACK_STAINED_GLASS_PANE);
        ItemStack grayGlass = createBorderItem(Material.GRAY_STAINED_GLASS_PANE);
        ItemStack lightGlass = createBorderItem(Material.LIGHT_GRAY_STAINED_GLASS_PANE);
        
        // Create a nice pattern
        for (int i = 0; i < inventory.getSize(); i++) {
            int row = i / 9;
            int col = i % 9;
            
            // Top and bottom rows - dark
            if (row == 0 || row == 4) {
                inventory.setItem(i, darkGlass);
            }
            // Edge columns - gray
            else if (col == 0 || col == 8) {
                inventory.setItem(i, grayGlass);
            }
            // Inner area - light
            else {
                inventory.setItem(i, lightGlass);
            }
        }
    }

    private void addHeaderInfo(Player player) {
        // Plugin info with live status (slot 4 - center top)
        int onlinePlayers = Bukkit.getOnlinePlayers().size();
        double tps = healthService != null && healthService.getLatest() != null 
            ? Math.min(20.0, healthService.getLatest().tps()) : 20.0;
        NamedTextColor tpsColor = tps >= 18.0 ? NamedTextColor.GREEN : 
                                   (tps >= 15.0 ? NamedTextColor.YELLOW : NamedTextColor.RED);
        
        inventory.setItem(4, createGuiItem(Material.NETHER_STAR,
                Component.text("⚡ SMPStats", NamedTextColor.GOLD).decorate(TextDecoration.BOLD),
                Component.text("Welcome, " + player.getName() + "!", NamedTextColor.WHITE),
                Component.empty(),
                Component.text("🟢 Players Online: ", NamedTextColor.GRAY)
                        .append(Component.text(String.valueOf(onlinePlayers), NamedTextColor.YELLOW)),
                Component.text("⚡ Server TPS: ", NamedTextColor.GRAY)
                        .append(Component.text(String.format("%.1f", tps), tpsColor))));
    }

    private Component getQuickStatsSummary(Player player) {
        Optional<StatsRecord> recordOpt = statsService.getStats(player.getUniqueId());
        if (recordOpt.isEmpty()) {
            return Component.text("No stats recorded yet", NamedTextColor.DARK_GRAY);
        }
        
        StatsRecord record = recordOpt.get();
        long hours = TimeUnit.MILLISECONDS.toHours(record.getPlaytimeMillis());
        long totalKills = record.getMobKills() + record.getPlayerKills();
        
        return Component.text("Playtime: " + hours + "h | Kills: " + totalKills + " | Deaths: " + record.getDeaths(), 
                NamedTextColor.AQUA);
    }

    private void addQuickTips() {
        // Tips in the bottom info row
        inventory.setItem(37, createGuiItem(Material.BOOK,
                Component.text("💡 Quick Tips", NamedTextColor.YELLOW),
                Component.text("• Use /stats for quick stats", NamedTextColor.GRAY),
                Component.text("• Stats update in real-time", NamedTextColor.GRAY),
                Component.text("• Check leaderboards daily!", NamedTextColor.GRAY)));
        
        inventory.setItem(43, createGuiItem(Material.COMPASS,
                Component.text("🌐 Web Dashboard", NamedTextColor.AQUA),
                Component.text("Access detailed analytics", NamedTextColor.GRAY),
                Component.text("at your server's web portal", NamedTextColor.GRAY)));
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    @Override
    public void open(Player player) {
        initializeItems(player);
        player.openInventory(inventory);
        
        // Register rainbow animation for the top row border (if enabled)
        if (plugin.getSettings().isGuiAnimatedBordersEnabled()) {
            plugin.getAnimatedBorderService().ifPresent(service -> {
                int[] topRowSlots = AnimatedBorderService.getTopRowSlots();
                service.registerAnimation(player, inventory, topRowSlots, AnimatedBorderService.AnimationPreset.RAINBOW);
            });
        }
    }

    @Override
    public void handleClick(InventoryClickEvent event) {
        Player player = (Player) event.getWhoClicked();
        playClickSound(player);
        
        if (event.getSlot() == 20) {
            // Open My Stats
            if (!player.hasPermission("smpstats.gui.stats")) {
                playErrorSound(player);
                player.sendMessage(Component.text("You do not have permission to view stats.", NamedTextColor.RED));
                return;
            }
            guiManager.openGui(player, new PlayerStatsGui(plugin, guiManager, statsService, player));
        } else if (event.getSlot() == 22) {
            // Open Server Health
            if (!player.hasPermission("smpstats.gui.health") && !player.hasPermission("smpstats.health")) {
                playErrorSound(player);
                player.sendMessage(Component.text("You do not have permission to view server health.", NamedTextColor.RED));
                return;
            }
            guiManager.openGui(player, new ServerHealthGui(plugin, guiManager, healthService));
        } else if (event.getSlot() == 24) {
            // Open Leaderboards
            if (!player.hasPermission("smpstats.gui.leaderboard")) {
                playErrorSound(player);
                player.sendMessage(Component.text("You do not have permission to view leaderboards.", NamedTextColor.RED));
                return;
            }
            guiManager.openGui(player, new LeaderboardsGui(plugin, guiManager, statsService, healthService, 
                    LeaderboardsGui.LeaderboardType.PLAYTIME, 0));
        } else if (event.getSlot() == 31) {
            // Open Admin Player Lookup
            if (!player.hasPermission("smpstats.admin")) {
                playErrorSound(player);
                player.sendMessage(Component.text("You do not have permission to use admin features.", NamedTextColor.RED));
                return;
            }
            plugin.getStatsStorage().ifPresentOrElse(
                    storage -> guiManager.openGui(player, new AdminPlayerLookupGui(plugin, guiManager, statsService, storage, player)),
                    () -> {
                        playErrorSound(player);
                        player.sendMessage(Component.text("Storage is not available.", NamedTextColor.RED));
                    }
            );
        } else if (event.getSlot() == SLOT_MENU_DOOR && menuPluginActive.getAsBoolean()) {
            // Back to the server menu
            player.closeInventory();
            player.performCommand(MENU_BACK_COMMAND);
        } else if (event.getSlot() == 40) {
            // Close menu
            player.closeInventory();
        }
    }
}
