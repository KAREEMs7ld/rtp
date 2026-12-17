package dev.rtp;

import org.bukkit.configuration.ConfigurationSection;

/** One random-teleport target area, read from the "dimensions" section of config.yml. */
public record Dimension(String key, boolean enabled, String world,
                        int minX, int maxX, int minZ, int maxZ, int minY, int maxY) {

    public static Dimension fromConfig(String key, ConfigurationSection s) {
        int x1 = s.getInt("min-x", -1000), x2 = s.getInt("max-x", 1000);
        int z1 = s.getInt("min-z", -1000), z2 = s.getInt("max-z", 1000);
        int y1 = s.getInt("min-y", 0), y2 = s.getInt("max-y", 320);
        return new Dimension(
                key.toLowerCase(),
                s.getBoolean("enabled", true),
                s.getString("world", "world"),
                Math.min(x1, x2), Math.max(x1, x2),
                Math.min(z1, z2), Math.max(z1, z2),
                Math.min(y1, y2), Math.max(y1, y2));
    }
}
