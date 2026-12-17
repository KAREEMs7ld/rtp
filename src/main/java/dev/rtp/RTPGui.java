package dev.rtp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class RTPGui implements Listener {

    /** Marks our inventory and remembers which slot leads to which dimension. */
    private static final class Holder implements InventoryHolder {
        final Map<Integer, String> slots = new HashMap<>();
        Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final RTPPlugin plugin;

    public RTPGui(RTPPlugin plugin) {
        this.plugin = plugin;
    }

    public void open(Player player) {
        ConfigurationSection g = plugin.getConfig().getConfigurationSection("gui");
        if (g == null) return;

        int rows = Math.max(1, Math.min(6, g.getInt("rows", 3)));
        Holder holder = new Holder();
        Inventory inv = Bukkit.createInventory(holder, rows * 9,
                plugin.mini().deserialize(g.getString("title", "<dark_gray>RANDOM TELEPORT")));
        holder.inventory = inv;

        for (Dimension d : plugin.dimensions()) {
            if (!d.enabled()) continue;
            ConfigurationSection s = g.getConfigurationSection("items." + d.key());
            if (s == null) continue;

            int slot = s.getInt("slot", -1);
            if (slot < 0 || slot >= rows * 9) continue;

            Material mat = Material.matchMaterial(s.getString("material", "STONE"));
            if (mat == null || !mat.isItem()) mat = Material.STONE;

            ItemStack item = new ItemStack(mat);
            ItemMeta meta = item.getItemMeta();
            meta.displayName(noItalic(plugin.mini().deserialize(s.getString("name", d.key()))));
            List<Component> lore = new ArrayList<>();
            for (String line : s.getStringList("lore")) {
                lore.add(noItalic(plugin.mini().deserialize(line)));
            }
            meta.lore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            item.setItemMeta(meta);

            inv.setItem(slot, item);
            holder.slots.put(slot, d.key());
        }
        player.openInventory(inv);
    }

    private static Component noItalic(Component c) {
        return c.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Holder holder)) return;
        e.setCancelled(true);

        if (!(e.getWhoClicked() instanceof Player player)) return;
        if (e.getClickedInventory() != e.getView().getTopInventory()) return;

        String key = holder.slots.get(e.getSlot());
        if (key == null) return;
        Dimension dim = plugin.dimension(key);
        if (dim == null) return;

        player.closeInventory();
        if (!plugin.canUseHere(player)) {
            plugin.send(player, "world-not-allowed");
            return;
        }
        plugin.teleports().start(player, dim);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Holder) e.setCancelled(true);
    }
}
