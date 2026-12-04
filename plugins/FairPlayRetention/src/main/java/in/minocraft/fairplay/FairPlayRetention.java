package in.minocraft.fairplay;

import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.node.Node;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class FairPlayRetention extends JavaPlugin implements Listener {
    private LuckPerms luckPerms;
    private UsageStore store;
    private HttpClient http;
    private final Map<UUID, Long> lastReport = new ConcurrentHashMap<>();
    private final Map<UUID, Long> combatAt = new ConcurrentHashMap<>();
    private int dailyMinutes;
    private long cooldownSeconds, combatSeconds;
    private String freeGroup, restrictedGroup;
    private boolean rankedIntegration;

    @Override public void onEnable() {
        saveDefaultConfig();
        dailyMinutes = Math.max(1, getConfig().getInt("free-ranked-minutes-per-day", 50));
        cooldownSeconds = Math.max(1, getConfig().getLong("report-cooldown-seconds", 60));
        combatSeconds = Math.max(1, getConfig().getLong("staff-combat-lock-seconds", 300));
        freeGroup = getConfig().getString("free-group", "default");
        restrictedGroup = getConfig().getString("restricted-group", "restricted");
        rankedIntegration = getConfig().getBoolean("ranked-session-integration-enabled", false);
        try { luckPerms = LuckPermsProvider.get(); }
        catch (IllegalStateException ex) {
            getLogger().severe("LuckPerms API unavailable.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        try {
            store = new UsageStore(getDataFolder().toPath().resolve("usage.properties"));
            store.load();
        } catch (Exception ex) {
            getLogger().severe("Cannot load usage store: " + ex.getMessage());
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        Bukkit.getPluginManager().registerEvents(this, this);
        getLogger().info("FairPlayRetention enabled. Ranked integration=" + rankedIntegration);
    }

    @EventHandler public void onJoin(PlayerJoinEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        LocalDate today = LocalDate.now();
        store.ensureDay(id, today);
        applyRestrictedIfNeeded(event.getPlayer(), store.getMinutes(id, today));
    }

    @EventHandler public void onCombat(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player) || !(event.getEntity() instanceof Player)) return;
        long now = System.currentTimeMillis();
        combatAt.put(((Player)event.getDamager()).getUniqueId(), now);
        combatAt.put(((Player)event.getEntity()).getUniqueId(), now);
    }

    /** PvP adapter must call for verified active-match Ranked seconds only. */
    public void recordRankedSeconds(UUID playerId, long seconds) {
        if (!rankedIntegration || playerId == null || seconds <= 0) return;
        Bukkit.getScheduler().runTask(this, () -> {
            LocalDate day = LocalDate.now();
            store.addSeconds(playerId, day, seconds);
            Player player = Bukkit.getPlayer(playerId);
            if (player != null) applyRestrictedIfNeeded(player, store.getMinutes(playerId, day));
            saveAsync();
        });
    }

    /** Moderation adapter must call before /mute, /freeze or /kick. */
    public boolean mayModerate(Player actor, Player target) {
        if (actor == null || target == null) return false;
        long now = System.currentTimeMillis(), window = combatSeconds * 1000L;
        Long a = combatAt.get(actor.getUniqueId()), t = combatAt.get(target.getUniqueId());
        return (a == null || now - a >= window) && (t == null || now - t >= window);
    }

    private void applyRestrictedIfNeeded(Player player, int usedMinutes) {
        if (usedMinutes < dailyMinutes || player.hasPermission("fairplayretention.exempt")) return;
        UUID id = player.getUniqueId();
        luckPerms.getUserManager().modifyUser(id, user -> {
            user.data().clear(Node.builder("group." + freeGroup).build());
            user.data().add(Node.builder("group." + restrictedGroup).build());
        }).exceptionally(ex -> {
            getLogger().warning("LuckPerms group update failed: " + ex.getMessage());
            return null;
        });
        player.sendMessage(ChatColor.YELLOW + "Daily Ranked access used. Unranked remains available; Ranked access resets tomorrow.");
    }

    private void saveAsync() {
        Bukkit.getScheduler().runTaskAsynchronously(this, () -> {
            try { store.save(); }
            catch (Exception ex) { getLogger().warning("Usage save failed: " + ex.getMessage()); }
        });
    }

    private void reportDiscord(String message) {
        String webhook = System.getenv("FAIRPLAY_DISCORD_WEBHOOK");
        if (webhook == null || webhook.isBlank()) return;
        String clean = message.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", " ").replace("\r", " ");
        HttpRequest request;
        try {
            request = HttpRequest.newBuilder(URI.create(webhook)).timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"content\":\"" + clean + "\"}", StandardCharsets.UTF_8))
                    .build();
        } catch (IllegalArgumentException ex) {
            getLogger().warning("Invalid Discord webhook URL.");
            return;
        }
        http.sendAsync(request, HttpResponse.BodyHandlers.discarding())
                .thenAccept(r -> { if (r.statusCode() >= 300) getLogger().warning("Discord HTTP " + r.statusCode()); })
                .exceptionally(ex -> { getLogger().warning("Discord delivery failed: " + ex.getMessage()); return null; });
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("howitworks")) {
            sender.sendMessage(ChatColor.AQUA + "MinoCraft: fair PvP, no paid combat advantage.");
            sender.sendMessage(ChatColor.GRAY + "Combat and core hotbar layouts are free for everyone.");
            sender.sendMessage(ChatColor.GRAY + "Free players get daily Ranked time; Unranked FFA stays available.");
            sender.sendMessage(ChatColor.GRAY + "Pass purchases support hosting and unlock convenience features.");
            sender.sendMessage(ChatColor.YELLOW + "Funding: ₹" + getConfig().getInt("discord.funding-current-inr", 0)
                    + " / ₹" + getConfig().getInt("discord.funding-monthly-target-inr", 99));
            return true;
        }
        if (command.getName().equalsIgnoreCase("report")) {
            if (!(sender instanceof Player)) { sender.sendMessage("Player-only command."); return true; }
            Player player = (Player)sender;
            if (args.length < 2) { player.sendMessage(ChatColor.RED + "Usage: /report <player> <reason>"); return true; }
            long now = System.currentTimeMillis(), wait = cooldownSeconds * 1000L;
            Long previous = lastReport.get(player.getUniqueId());
            if (previous != null && now - previous < wait) {
                player.sendMessage(ChatColor.RED + "Wait " + Math.max(1, (wait - now + previous + 999) / 1000) + "s.");
                return true;
            }
            String target = args[0].replaceAll("[^A-Za-z0-9_]", "");
            String reason = String.join(" ", Arrays.copyOfRange(args, 1, args.length)).replaceAll("[\\p{Cntrl}]", "");
            if (target.isEmpty() || reason.length() < 5 || reason.length() > 180) {
                player.sendMessage(ChatColor.RED + "Provide a valid target and 5–180 character reason.");
                return true;
            }
            lastReport.put(player.getUniqueId(), now);
            reportDiscord("Report from " + player.getName() + " against " + target + ": " + reason);
            player.sendMessage(ChatColor.GREEN + "Report submitted to staff.");
            return true;
        }
        return false;
    }

    @Override public void onDisable() {
        if (store != null) try { store.save(); }
        catch (Exception ex) { getLogger().severe("Final save failed: " + ex.getMessage()); }
    }
}
