package pl.astrasmp.spawn;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import java.util.List;

public class FlagMenu implements InventoryHolder {
    final Region region;
    private Inventory inventory;

    private FlagMenu(Region region) { this.region = region; }

    static void open(Player p, Region r) {
        FlagMenu menu = new FlagMenu(r);
        menu.inventory = Bukkit.createInventory(menu, 18, "Flagi: " + r.name);
        menu.draw();
        p.openInventory(menu.inventory);
    }

    void draw() {
        for (Flag f : Flag.values()) {
            ItemStack item = new ItemStack(f.icon);
            ItemMeta meta = item.getItemMeta();
            boolean on = region.flags.get(f);
            meta.setDisplayName(ChatColor.AQUA + f.label);
            meta.setLore(List.of(on ? ChatColor.GREEN + "Dozwolone" : ChatColor.RED + "Zablokowane",
                    ChatColor.GRAY + "Kliknij, aby zmienić"));
            item.setItemMeta(meta);
            inventory.setItem(f.ordinal(), item);
        }
    }

    @Override
    public Inventory getInventory() { return inventory; }
}
