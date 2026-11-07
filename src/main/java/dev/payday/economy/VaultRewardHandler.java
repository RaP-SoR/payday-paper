package dev.payday.economy;

import dev.payday.config.RewardDefinition;
import java.util.logging.Logger;
import org.bukkit.entity.Player;

public final class VaultRewardHandler implements RewardHandler {

    private final CurrencyFormatter currencyFormatter;

    public VaultRewardHandler(Logger logger, CurrencyFormatter currencyFormatter) {
        this.currencyFormatter = currencyFormatter;
    }

    public void hook() {
        currencyFormatter.hook();
    }

    @Override
    public String type() {
        return "vault";
    }

    @Override
    public boolean isAvailable() {
        return currencyFormatter.hasEconomy();
    }

    @Override
    public boolean pay(Player player, RewardDefinition reward) {
        if (!isAvailable() || reward == null || reward.amount() <= 0.0) {
            return false;
        }
        return currencyFormatter.economy().depositPlayer(player, reward.amount()).transactionSuccess();
    }

    @Override
    public String format(RewardDefinition reward) {
        if (reward == null) {
            return currencyFormatter.format(0.0);
        }
        return currencyFormatter.format(reward.amount());
    }
}
