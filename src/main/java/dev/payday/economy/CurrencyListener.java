package dev.payday.economy;

import net.milkbowl.vault.economy.Economy;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.event.server.ServiceRegisterEvent;

/**
 * Re-hooks currency when Vault or an Economy service becomes available after Payday.
 */
public final class CurrencyListener implements Listener {

    private final CurrencyFormatter currencyFormatter;

    public CurrencyListener(CurrencyFormatter currencyFormatter) {
        this.currencyFormatter = currencyFormatter;
    }

    @EventHandler
    public void onPluginEnable(PluginEnableEvent event) {
        if ("Vault".equalsIgnoreCase(event.getPlugin().getName())) {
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
