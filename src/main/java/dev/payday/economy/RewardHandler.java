package dev.payday.economy;

import dev.payday.config.RewardDefinition;
import org.bukkit.entity.Player;

public interface RewardHandler {

    String type();

    boolean isAvailable();

    boolean pay(Player player, RewardDefinition reward);

    String format(RewardDefinition reward);
}
