package dev.payday.session;

import org.bukkit.OfflinePlayer;
import org.bukkit.Statistic;

/**
 * Reads vanilla Minecraft playtime. {@link Statistic#PLAY_ONE_MINUTE} is stored in ticks.
 */
public final class PlaytimeService {

    public long vanillaPlaySeconds(OfflinePlayer player) {
        if (player == null || (!player.hasPlayedBefore() && !player.isOnline())) {
            return 0L;
        }
        try {
            int ticks = player.getStatistic(Statistic.PLAY_ONE_MINUTE);
            return Math.max(0L, ticks / 20L);
        } catch (IllegalArgumentException | UnsupportedOperationException exception) {
            return 0L;
        }
    }
}
