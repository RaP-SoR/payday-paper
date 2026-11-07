package dev.payday.economy;

import dev.payday.config.RewardDefinition;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;
import org.bukkit.entity.Player;

public final class RewardService {

    private final Map<String, RewardHandler> handlers = new HashMap<>();
    private final Logger logger;
    private final CurrencyFormatter currencyFormatter;

    public RewardService(Logger logger, CurrencyFormatter currencyFormatter) {
        this.logger = logger;
        this.currencyFormatter = currencyFormatter;
        // Initial hook is done by CurrencyFormatter / plugin; keep field for refresh
    }

    public CurrencyFormatter currencyFormatter() {
        return currencyFormatter;
    }

    public void register(RewardHandler handler) {
        handlers.put(handler.type().toLowerCase(), handler);
    }

    public void refresh() {
        currencyFormatter.hook();
        currencyFormatter.reloadSymbol();
        for (RewardHandler handler : handlers.values()) {
            if (handler instanceof VaultRewardHandler vault) {
                vault.hook();
            }
        }
    }

    public Optional<RewardHandler> handler(String type) {
        if (type == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(handlers.get(type.toLowerCase()));
    }

    public boolean pay(Player player, RewardDefinition reward) {
        if (reward == null || !reward.isPayable()) {
            return false;
        }
        RewardHandler handler = handlers.get(reward.type().toLowerCase());
        if (handler == null) {
            logger.warning("No reward handler for type '" + reward.type() + "'");
            return false;
        }
        if (!handler.isAvailable()) {
            logger.warning("Reward handler '" + reward.type() + "' is unavailable; skipping payout for "
                    + player.getName());
            return false;
        }
        return handler.pay(player, reward);
    }

    public String format(RewardDefinition reward) {
        if (reward == null) {
            return currencyFormatter.format(0.0);
        }
        return handler(reward.type())
                .map(handler -> handler.format(reward))
                .orElseGet(() -> currencyFormatter.format(reward.amount()));
    }

    public String formatAmount(double amount) {
        return currencyFormatter.format(amount);
    }

    public String currencySymbol() {
        return currencyFormatter.currencySymbol();
    }

    public boolean isAvailable(String type) {
        return handler(type).map(RewardHandler::isAvailable).orElse(false);
    }
}
