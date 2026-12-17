package dev.rtp;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public final class RTPCommand implements CommandExecutor, TabCompleter {

    private final RTPPlugin plugin;

    public RTPCommand(RTPPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length >= 1 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("rtp.admin")) return true;
            plugin.loadSettings();
            plugin.send(sender, "reloaded");
            return true;
        }

        if (!(sender instanceof Player player)) {
            plugin.send(sender, "players-only");
            return true;
        }

        // Block /rtp in every world that is not in allowed-worlds
        if (!plugin.canUseHere(player)) {
            plugin.send(player, "world-not-allowed");
            return true;
        }

        if (args.length == 0) {
            plugin.gui().open(player);
            return true;
        }

        Dimension dim = plugin.dimension(args[0]);
        if (dim == null) {
            String list = plugin.dimensions().stream().map(Dimension::key).collect(Collectors.joining(", "));
            plugin.send(player, "unknown-destination", "list", list);
            return true;
        }
        plugin.teleports().start(player, dim);
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) return List.of();
        List<String> out = new ArrayList<>();
        for (Dimension d : plugin.dimensions()) {
            if (d.enabled()) out.add(d.key());
        }
        if (sender.hasPermission("rtp.admin")) out.add("reload");
        String typed = args[0].toLowerCase();
        out.removeIf(s -> !s.startsWith(typed));
        return out;
    }
}
