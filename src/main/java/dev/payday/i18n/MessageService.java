package dev.payday.i18n;

import dev.payday.config.ConfigUpdater;
import dev.payday.config.PluginConfig;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class MessageService {

    private static final MiniMessage MINI = MiniMessage.miniMessage();

    private final JavaPlugin plugin;
    private PluginConfig config;
    private final Map<String, FileConfiguration> languages = new HashMap<>();

    public MessageService(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void reload(PluginConfig config) {
        this.config = config;
        languages.clear();
        ConfigUpdater.updateMessages(plugin, "de");
        ConfigUpdater.updateMessages(plugin, "en");
        loadLanguage("de");
        loadLanguage("en");
    }

    private void loadLanguage(String language) {
        File file = new File(plugin.getDataFolder(), "messages/" + language + ".yml");
        FileConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        InputStream defaults = plugin.getResource("messages/" + language + ".yml");
        if (defaults != null) {
            YamlConfiguration defaultYaml = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(defaults, StandardCharsets.UTF_8)
            );
            yaml.setDefaults(defaultYaml);
        }
        languages.put(language, yaml);
    }

    public String resolveLanguage(CommandSender sender) {
        if (config == null) {
            return "en";
        }
        if (config.languageMode() == PluginConfig.LanguageMode.FIXED) {
            return config.defaultLanguage();
        }
        if (sender instanceof Player player) {
            Locale locale = player.locale();
            return PluginConfig.normalizeLanguage(locale.toLanguageTag());
        }
        return config.defaultLanguage();
    }

    public Component component(CommandSender sender, String key, Map<String, String> placeholders) {
        String language = resolveLanguage(sender);
        FileConfiguration yaml = languages.getOrDefault(language, languages.get("en"));
        if (yaml == null) {
            return Component.text(key);
        }
        String raw = yaml.getString(key);
        if (raw == null || raw.isBlank()) {
            FileConfiguration fallback = languages.get("en");
            raw = fallback == null ? key : fallback.getString(key, key);
        }
        if (placeholders != null) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                String value = entry.getValue() == null ? "" : entry.getValue();
                // Escape so Essentials symbols like <, > or legacy tags don't break MiniMessage
                raw = raw.replace("{" + entry.getKey() + "}", MINI.escapeTags(value));
            }
        }
        try {
            return MINI.deserialize(raw);
        } catch (Exception exception) {
            plugin.getLogger().log(Level.WARNING, "Invalid MiniMessage for key " + key, exception);
            return Component.text(raw);
        }
    }

    public Component prefixed(CommandSender sender, String key, Map<String, String> placeholders) {
        Component prefix = component(sender, "prefix", Map.of());
        return prefix.append(component(sender, key, placeholders));
    }

    public void send(CommandSender sender, String key) {
        send(sender, key, Map.of());
    }

    public void send(CommandSender sender, String key, Map<String, String> placeholders) {
        sender.sendMessage(prefixed(sender, key, placeholders));
    }

    public void sendRaw(CommandSender sender, String key, Map<String, String> placeholders) {
        sender.sendMessage(component(sender, key, placeholders));
    }

    public void sendActionBar(Player player, String key, Map<String, String> placeholders) {
        player.sendActionBar(component(player, key, placeholders));
    }
}
