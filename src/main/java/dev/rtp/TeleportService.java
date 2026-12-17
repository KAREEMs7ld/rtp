package dev.rtp;

import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class TeleportService {

    /** Blocks that are never a safe floor or never safe to stand inside. */
    private static final Set<Material> UNSAFE = Set.of(
            Material.LAVA, Material.WATER, Material.FIRE, Material.SOUL_FIRE,
            Material.CACTUS, Material.MAGMA_BLOCK, Material.CAMPFIRE, Material.SOUL_CAMPFIRE,
            Material.COBWEB, Material.SWEET_BERRY_BUSH, Material.POWDER_SNOW,
            Material.WITHER_ROSE, Material.POINTED_DRIPSTONE, Material.BEDROCK);

    private final RTPPlugin plugin;
    private final Set<UUID> active = new HashSet<>();

    public TeleportService(RTPPlugin plugin) {
        this.plugin = plugin;
    }

    public void start(Player player, Dimension dim) {
        UUID id = player.getUniqueId();

        if (!dim.enabled()) {
            plugin.send(player, "dimension-disabled");
            return;
        }
        World target = Bukkit.getWorld(dim.world());
        if (target == null) {
            plugin.send(player, "world-not-loaded");
            return;
        }
        if (!active.add(id)) {
            plugin.send(player, "already-teleporting");
            return;
        }

        int seconds = Math.max(0, plugin.getConfig().getInt("teleport.countdown-seconds", 5));
        double maxMove = plugin.getConfig().getDouble("teleport.move-cancel-distance", 2.0);
        int attempts = Math.max(1, plugin.getConfig().getInt("teleport.max-location-attempts", 80));

        if (seconds == 0) {
            beginSearch(player, dim, target, attempts);
            return;
        }

        Location origin = player.getLocation().clone();
        new BukkitRunnable() {
            int ticksLeft = seconds * 20;
            int lastShown = -1;

            @Override
            public void run() {
                if (!player.isOnline()) {
                    active.remove(id);
                    cancel();
                    return;
                }
                Location now = player.getLocation();
                if (now.getWorld() != origin.getWorld() || now.distance(origin) > maxMove) {
                    active.remove(id);
                    cancel();
                    plugin.send(player, "cancelled");
                    return;
                }
                if (ticksLeft <= 0) {
                    cancel();
                    beginSearch(player, dim, target, attempts);
                    return;
                }
                int secLeft = (int) Math.ceil(ticksLeft / 20.0);
                if (secLeft != lastShown) {
                    lastShown = secLeft;
                    plugin.actionBar(player, "countdown", "seconds", String.valueOf(secLeft));
                }
                ticksLeft -= 5;
            }
        }.runTaskTimer(plugin, 0L, 5L);
    }

    private void beginSearch(Player player, Dimension dim, World world, int attempts) {
        plugin.send(player, "searching", "dimension", plugin.displayName(dim));
        search(player, dim, world, attempts);
    }

    private void search(Player player, Dimension dim, World world, int attemptsLeft) {
        UUID id = player.getUniqueId();
        if (!player.isOnline()) {
            active.remove(id);
            return;
        }
        if (attemptsLeft <= 0) {
            active.remove(id);
            plugin.send(player, "failed");
            return;
        }

        ThreadLocalRandom r = ThreadLocalRandom.current();
        int x = r.nextInt(dim.minX(), dim.maxX() + 1);
        int z = r.nextInt(dim.minZ(), dim.maxZ() + 1);

        world.getChunkAtAsync(x >> 4, z >> 4).thenAccept(chunk -> {
            Location loc = findSafe(world, dim, x, z);
            if (loc == null) {
                search(player, dim, world, attemptsLeft - 1);
                return;
            }
            player.teleportAsync(loc).thenAccept(ok -> {
                active.remove(id);
                if (ok) {
                    plugin.send(player, "success",
                            "dimension", plugin.displayName(dim),
                            "x", String.valueOf(loc.getBlockX()),
                            "y", String.valueOf(loc.getBlockY()),
                            "z", String.valueOf(loc.getBlockZ()));
                } else {
                    plugin.send(player, "failed");
                }
            });
        }).exceptionally(t -> {
            active.remove(id);
            plugin.send(player, "failed");
            return null;
        });
    }

    // -------------------------------------------------------- safe location

    private Location findSafe(World world, Dimension dim, int x, int z) {
        int minY = Math.max(dim.minY(), world.getMinHeight());
        int maxY = Math.min(dim.maxY(), world.getMaxHeight() - 1);

        Location loc;
        if (world.getEnvironment() == World.Environment.NETHER) {
            // The nether has a bedrock roof, so scan the column from the top down for a cave floor.
            loc = null;
            for (int y = maxY - 2; y >= minY && loc == null; y--) {
                loc = check(world, x, y, z, minY, maxY);
            }
        } else {
            // Overworld / End: take the top-most block of the column (void columns are rejected).
            int top = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
            loc = check(world, x, top, z, minY, maxY);
        }

        if (loc != null && !world.getWorldBorder().isInside(loc)) return null;
        return loc;
    }

    /** groundY is the block to stand on; the player's feet end up at groundY + 1. */
    private Location check(World world, int x, int groundY, int z, int minY, int maxY) {
        int feetY = groundY + 1;
        if (groundY < minY || feetY + 1 > maxY) return null;

        Block ground = world.getBlockAt(x, groundY, z);
        if (!ground.getType().isSolid() || UNSAFE.contains(ground.getType())) return null;
        if (!isClear(world.getBlockAt(x, feetY, z)) || !isClear(world.getBlockAt(x, feetY + 1, z))) return null;

        float yaw = ThreadLocalRandom.current().nextFloat() * 360f;
        return new Location(world, x + 0.5, feetY, z + 0.5, yaw, 0f);
    }

    private boolean isClear(Block b) {
        return b.isPassable() && !b.isLiquid() && !UNSAFE.contains(b.getType());
    }
}
