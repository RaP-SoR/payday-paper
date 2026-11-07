package dev.payday.config;

import org.bukkit.configuration.ConfigurationSection;

public record RewardDefinition(String type, double amount) {

    public static RewardDefinition from(ConfigurationSection section) {
        if (section == null) {
            return new RewardDefinition("vault", 0.0);
        }
        String type = section.getString("type", "vault");
        double amount = section.getDouble("amount", 0.0);
        return new RewardDefinition(type == null ? "vault" : type.toLowerCase(), amount);
    }

    public boolean isPayable() {
        return amount > 0.0 && type != null && !type.isBlank();
    }
}
