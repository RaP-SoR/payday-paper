package dev.payday.session;

import com.earth2me.essentials.Essentials;
import com.earth2me.essentials.User;
import dev.payday.config.AfkMode;
import dev.payday.config.PluginConfig;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

public final class ActivityTracker {

    private final Map<UUID, Long> lastActivity = new ConcurrentHashMap<>();
    private final Map<UUID, Location> lastLocations = new ConcurrentHashMap<>();
    private final AtomicBoolean essentialsFallbackLogged = new AtomicBoolean(false);
    private PluginConfig config;
    private Essentials essentials;
    private AfkMode effectiveMode = AfkMode.INTERNAL;

    public void reload(PluginConfig config) {
        this.config = config;
        hookEssentials();
        resolveEffectiveMode();
    }

    public void hookEssentials() {
        Plugin plugin = Bukkit.getPluginManager().getPlugin("Essentials");
        if (plugin instanceof Essentials essentialsPlugin && plugin.isEnabled()) {
            essentials = essentialsPlugin;
        } else {
            essentials = null;
        }
        resolveEffectiveMode();
    }

    private void resolveEffectiveMode() {
        if (config == null) {
            effectiveMode = AfkMode.INTERNAL;
            return;
        }
        AfkMode configured = config.afkMode();
        if (configured.usesEssentials() && essentials == null) {
            effectiveMode = AfkMode.INTERNAL;
            if (essentialsFallbackLogged.compareAndSet(false, true)) {
                Bukkit.getLogger().warning(
                        "[Payday] AFK mode '" + configured.name().toLowerCase()
                                + "' needs Essentials; falling back to internal AFK checks."
                );
            }
            return;
        }
        essentialsFallbackLogged.set(false);
        effectiveMode = configured;
    }

    public AfkMode effectiveMode() {
        return effectiveMode;
    }

    public boolean isEssentialsHooked() {
        return essentials != null;
    }

    public void trackJoin(Player player) {
        long now = System.currentTimeMillis();
        lastActivity.put(player.getUniqueId(), now);
        lastLocations.put(player.getUniqueId(), player.getLocation().clone());
    }

    public void trackQuit(UUID uuid) {
        lastActivity.remove(uuid);
        lastLocations.remove(uuid);
    }

    public void markActive(Player player) {
        lastActivity.put(player.getUniqueId(), System.currentTimeMillis());
    }

    public void handleMovement(Player player, Location to) {
        if (to == null || config == null) {
            return;
        }
        Location previous = lastLocations.put(player.getUniqueId(), to.clone());
        if (previous == null) {
            markActive(player);
            return;
        }
        if (previous.getWorld() == null || to.getWorld() == null || !previous.getWorld().equals(to.getWorld())) {
            return;
        }
        double distance = previous.distance(to);
        // Any real position change counts (no minimum distance). Large jumps = teleport, ignored.
        if (distance > 0.0 && distance < 64.0) {
            markActive(player);
        }
    }

    /**
     * AFK pauses payday progress. Stored progress stays; only active playtime counts.
     */
    public boolean isAfk(Player player) {
        if (config == null) {
            return false;
        }
        if (effectiveMode.usesEssentials() && essentials != null) {
            User user = essentials.getUser(player);
            if (user != null && user.isAfk()) {
                return true;
            }
            if (effectiveMode == AfkMode.ESSENTIALS) {
                return false;
            }
        }
        if (!effectiveMode.usesInternal()) {
            return false;
        }
        Long last = lastActivity.get(player.getUniqueId());
        if (last == null) {
            return true;
        }
        return System.currentTimeMillis() - last >= config.afkTimeoutMillis();
    }

    public long lastActivityMillis(UUID uuid) {
        return lastActivity.getOrDefault(uuid, 0L);
    }
}
