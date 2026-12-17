package dev.rtp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

public final class RTPPlugin extends JavaPlugin {

    private final MiniMessage mm = MiniMessage.miniMessage();
    private final Map<String, Dimension> dimensions = new LinkedHashMap<>();
    private TeleportService teleports;
    private RTPGui gui;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadSettings();

        teleports = new TeleportService(this);
        gui = new RTPGui(this);
        getServer().getPluginManager().registerEvents(gui, this);

        PluginCommand cmd = getCommand("rtp");
        if (cmd != null) {
            RTPCommand handler = new RTPCommand(this);
            cmd.setExecutor(handler);
            cmd.setTabCompleter(handler);
        }
    }

    public void loadSettings() {
        reloadConfig();
        dimensions.clear();
        ConfigurationSection sec = getConfig().getConfigurationSection("dimensions");
        if (sec == null) return;
        for (String key : sec.getKeys(false)) {
            ConfigurationSection s = sec.getConfigurationSection(key);
            if (s != null) dimensions.put(key.toLowerCase(), Dimension.fromConfig(key, s));
        }
    }

    public Collection<Dimension> dimensions() {
        return dimensions.values();
    }

    public Dimension dimension(String key) {
        return key == null ? null : dimensions.get(key.toLowerCase());
    }

    public TeleportService teleports() {
        return teleports;
    }

    public RTPGui gui() {
        return gui;
    }

    /** True if the player may run /rtp from the world he is standing in. */
    public boolean canUseHere(Player p) {
        if (p.hasPermission("rtp.bypass.world")) return true;
        String current = p.getWorld().getName();
        for (String w : getConfig().getStringList("allowed-worlds")) {
            if (w.equalsIgnoreCase(current)) return true;
        }
        return false;
    }

    public String displayName(Dimension d) {
        return getConfig().getString("gui.items." + d.key() + ".display-name", d.key());
    }

    // ----------------------------------------------------------- messages

    /** Builds a message component from messages.<path>; returns null when empty/disabled. */
    public Component message(String path, String... replacements) {
        String raw = getConfig().getString("messages." + path, "");
        if (raw.isEmpty()) return null;
        for (int i = 0; i + 1 < replacements.length; i += 2) {
            raw = raw.replace("{" + replacements[i] + "}", replacements[i + 1]);
        }
        return mm.deserialize(getConfig().getString("messages.prefix", "") + raw);
    }

    public void send(CommandSender to, String path, String... replacements) {
        Component c = message(path, replacements);
        if (c != null) to.sendMessage(c);
    }

    public void actionBar(Player to, String path, String... replacements) {
        Component c = message(path, replacements);
        if (c != null) to.sendActionBar(c);
    }

    public MiniMessage mini() {
        return mm;
    }
}
