package pl.astrasmp.spawn;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.hanging.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public class RegionListener implements Listener {
    private final SpawnPlugin plugin;

    RegionListener(SpawnPlugin plugin) { this.plugin = plugin; }

    private boolean denied(Location l, Flag f, Player p) {
        Region r = plugin.regionAt(l);
        if (r == null || r.flags.get(f)) return false;
        return !(p != null && r.bypass && p.hasPermission("spawn.bypass"));
    }

    private void check(Cancellable e, Location l, Flag f, Player p) {
        if (denied(l, f, p)) e.setCancelled(true);
    }

    @EventHandler
    public void wand(PlayerInteractEvent e) {
        ItemStack item = e.getItem();
        Block b = e.getClickedBlock();
        if (b == null || item == null || !item.hasItemMeta() || !e.getPlayer().hasPermission("spawn.admin")
                || !item.getItemMeta().getPersistentDataContainer().has(plugin.wandKey, PersistentDataType.BYTE)) return;
        int i = e.getAction() == Action.LEFT_CLICK_BLOCK ? 0 : 1;
        e.setCancelled(true);
        plugin.selections.computeIfAbsent(e.getPlayer().getUniqueId(), k -> new Location[2])[i] = b.getLocation();
        SpawnPlugin.msg(e.getPlayer(), "Róg " + (i + 1) + ": " + b.getX() + " " + b.getY() + " " + b.getZ());
    }

    @EventHandler(ignoreCancelled = true)
    public void place(BlockPlaceEvent e) { check(e, e.getBlock().getLocation(), Flag.BUDOWANIE, e.getPlayer()); }

    @EventHandler(ignoreCancelled = true)
    public void destroy(BlockBreakEvent e) { check(e, e.getBlock().getLocation(), Flag.NISZCZENIE, e.getPlayer()); }

    @EventHandler(ignoreCancelled = true)
    public void bucketOut(PlayerBucketEmptyEvent e) { check(e, e.getBlock().getLocation(), Flag.BUDOWANIE, e.getPlayer()); }

    @EventHandler(ignoreCancelled = true)
    public void bucketIn(PlayerBucketFillEvent e) { check(e, e.getBlock().getLocation(), Flag.NISZCZENIE, e.getPlayer()); }

    @EventHandler(ignoreCancelled = true)
    public void hanging(HangingBreakByEntityEvent e) {
        check(e, e.getEntity().getLocation(), Flag.NISZCZENIE, e.getRemover() instanceof Player p ? p : null);
    }

    @EventHandler
    public void interact(PlayerInteractEvent e) {
        Block b = e.getClickedBlock();
        if (b == null) return;
        boolean use = e.getAction() == Action.PHYSICAL
                || (e.getAction() == Action.RIGHT_CLICK_BLOCK && b.getType().isInteractable());
        if (use && denied(b.getLocation(), Flag.INTERAKCJA, e.getPlayer()))
            e.setUseInteractedBlock(Event.Result.DENY);
    }

    @EventHandler(ignoreCancelled = true)
    public void entityUse(PlayerInteractEntityEvent e) {
        check(e, e.getRightClicked().getLocation(), Flag.INTERAKCJA, e.getPlayer());
    }

    @EventHandler(ignoreCancelled = true)
    public void damage(EntityDamageEvent e) {
        if (e.getEntity() instanceof Player p) {
            Region r = plugin.regionAt(p.getLocation());
            boolean byPlayer = e instanceof EntityDamageByEntityEvent h && attacker(h.getDamager()) != null;
            if (r != null && !byPlayer && !r.flags.get(Flag.OBRAZENIA)) e.setCancelled(true);
        }
    }

    private static Player attacker(Entity d) {
        if (d instanceof Player p) return p;
        if (d instanceof Projectile pr && pr.getShooter() instanceof Player p) return p;
        return null;
    }

    @EventHandler(ignoreCancelled = true)
    public void hit(EntityDamageByEntityEvent e) {
        Player a = attacker(e.getDamager());
        if (a == null || a.equals(e.getEntity())) return;
        if (e.getEntity() instanceof Player v) {
            check(e, v.getLocation(), Flag.PVP, a);
            check(e, a.getLocation(), Flag.PVP, a);
        } else if (e.getEntity() instanceof ArmorStand || e.getEntity() instanceof Hanging) {
            check(e, e.getEntity().getLocation(), Flag.NISZCZENIE, a);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void food(FoodLevelChangeEvent e) {
        if (e.getEntity() instanceof Player p && e.getFoodLevel() < p.getFoodLevel()
                && denied(p.getLocation(), Flag.GLOD, null)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void mobs(CreatureSpawnEvent e) {
        if (e.getEntity() instanceof Enemy && e.getSpawnReason() != CreatureSpawnEvent.SpawnReason.CUSTOM)
            check(e, e.getLocation(), Flag.MOBY, null);
    }

    @EventHandler(ignoreCancelled = true)
    public void drop(PlayerDropItemEvent e) { check(e, e.getPlayer().getLocation(), Flag.WYRZUCANIE, e.getPlayer()); }

    @EventHandler(ignoreCancelled = true)
    public void pickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p) check(e, e.getItem().getLocation(), Flag.PODNOSZENIE, p);
    }

    @EventHandler(ignoreCancelled = true)
    public void explode(EntityExplodeEvent e) {
        e.blockList().removeIf(b -> denied(b.getLocation(), Flag.WYBUCHY, null));
    }

    @EventHandler(ignoreCancelled = true)
    public void explodeBlock(BlockExplodeEvent e) {
        e.blockList().removeIf(b -> denied(b.getLocation(), Flag.WYBUCHY, null));
    }

    @EventHandler
    public void click(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof FlagMenu menu)) return;
        e.setCancelled(true);
        int slot = e.getRawSlot();
        if (slot < 0 || slot >= Flag.values().length || !e.getWhoClicked().hasPermission("spawn.admin")
                || plugin.regions.get(menu.region.name) != menu.region) return;
        Flag f = Flag.values()[slot];
        menu.region.flags.put(f, !menu.region.flags.get(f));
        plugin.save();
        menu.draw();
    }

    @EventHandler
    public void drag(InventoryDragEvent e) {
        if (e.getInventory().getHolder() instanceof FlagMenu) e.setCancelled(true);
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        plugin.cancelTeleport(e.getPlayer().getUniqueId());
        plugin.selections.remove(e.getPlayer().getUniqueId());
    }
}
