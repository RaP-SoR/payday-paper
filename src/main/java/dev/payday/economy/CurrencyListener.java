package dev.payday.economy;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.event.server.ServiceRegisterEvent;
import net.milkbowl.vault.economy.Economy;

/**
 * Re-hooks currency when Vault/Essentials become available after Payday.
 */
public final class CurrencyListener implements Listener {

    private final CurrencyFormatter currencyFormatter;

    public CurrencyListener(CurrencyFormatter currencyFormatter) {
        this.currencyFormatter = currencyFormatter;
    }

    @EventHandler
    public void onPluginEnable(PluginEnableEvent event) {
        String name = event.getPlugin().getName();
        if ("Essentials".equalsIgnoreCase(name) || "Vault".equalsIgnoreCase(name)) {
            currencyFormatter.hook();
        }
    }

    @EventHandler
    public void onServiceRegister(ServiceRegisterEvent event) {
        if (Economy.class.isAssignableFrom(event.getProvider().getService())) {
            currencyFormatter.hook();
        }
    }
}
