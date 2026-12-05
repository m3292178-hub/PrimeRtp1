package anarchy.rtp;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

public class RtpPlugin extends JavaPlugin implements Listener {

    private static class MenuHolder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    private final Random random = new Random();
    private final Map<UUID, Long> cooldowns = new HashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }
        openMenu(player);
        return true;
    }

    private void openMenu(Player player) {
        Inventory inv = Bukkit.createInventory(new MenuHolder(), 9, "§8Random Teleport");
        inv.setItem(3, item(Material.GRASS_BLOCK, "§aOverworld", "§7Click to RTP"));
        inv.setItem(4, item(Material.NETHERRACK, "§cNether", "§7Click to RTP"));
        inv.setItem(5, item(Material.END_STONE, "§dEnd", "§7Click to RTP"));
        player.openInventory(inv);
    }

    private ItemStack item(Material m, String name, String lore) {
        ItemStack it = new ItemStack(m);
        ItemMeta meta = it.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(List.of(lore));
        it.setItemMeta(meta);
        return it;
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof MenuHolder)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player player)) return;
        if (e.getClickedInventory() != e.getInventory()) return;

        String key = switch (e.getSlot()) {
            case 3 -> "overworld";
            case 4 -> "nether";
            case 5 -> "end";
            default -> null;
        };
        if (key == null) return;

        player.closeInventory();
        rtp(player, key);
    }

    private void rtp(Player player, String key) {
        int cooldownSec = getConfig().getInt("cooldown-seconds", 30);
        long now = System.currentTimeMillis();
        Long last = cooldowns.get(player.getUniqueId());
        if (last != null && now - last < cooldownSec * 1000L) {
            long left = (cooldownSec * 1000L - (now - last)) / 1000 + 1;
            player.sendMessage("§cWait " + left + "s.");
            return;
        }

        String worldName = getConfig().getString("worlds." + key);
        World world = worldName == null ? null : Bukkit.getWorld(worldName);
        if (world == null) {
            player.sendMessage("§cWorld not found: " + worldName + " (check config.yml)");
            return;
        }

        int radius = getConfig().getInt("radius." + key, 10000);

        for (int i = 0; i < 40; i++) {
            int x = random.nextInt(radius * 2 + 1) - radius;
            int z = random.nextInt(radius * 2 + 1) - radius;
            int y = findY(world, x, z);
            if (y == Integer.MIN_VALUE) continue;

            Location loc = new Location(world, x + 0.5, y, z + 0.5);
            player.teleportAsync(loc);
            cooldowns.put(player.getUniqueId(), now);
            player.sendMessage("§aTeleported to " + x + ", " + y + ", " + z);
            return;
        }
        player.sendMessage("§cNo safe spot found, try again.");
    }

    // Returns the Y where the player stands, or MIN_VALUE if unsafe
    private int findY(World world, int x, int z) {
        switch (world.getEnvironment()) {
            case NETHER -> {
                for (int y = 120; y > 32; y--) {
                    Material ground = world.getBlockAt(x, y, z).getType();
                    if (ground.isSolid()
                            && ground != Material.BEDROCK
                            && ground != Material.MAGMA_BLOCK
                            && world.getBlockAt(x, y + 1, z).getType().isAir()
                            && world.getBlockAt(x, y + 2, z).getType().isAir()) {
                        return y + 1;
                    }
                }
                return Integer.MIN_VALUE;
            }
            default -> {
                int y = world.getHighestBlockYAt(x, z);
                Material ground = world.getBlockAt(x, y, z).getType();
                if (ground.isAir() || ground == Material.WATER || ground == Material.LAVA
                        || ground == Material.MAGMA_BLOCK || ground == Material.BEDROCK) {
                    return Integer.MIN_VALUE;
                }
                return y + 1;
            }
        }
    }
}
