package pl.astrasmp.spawn;

import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class SpawnPlugin extends JavaPlugin {
    final Map<String, Region> regions = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    final Map<UUID, Location[]> selections = new HashMap<>();
    final Map<UUID, BukkitTask> teleports = new HashMap<>();
    private YamlConfiguration data = new YamlConfiguration();
    private File file;
    NamespacedKey wandKey;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        file = new File(getDataFolder(), "data.yml");
        wandKey = new NamespacedKey(this, "wand");
        load();
        getServer().getPluginManager().registerEvents(new RegionListener(this), this);
    }

    static void msg(CommandSender s, String text) {
        s.sendMessage(ChatColor.translateAlternateColorCodes('&', "&8[&bSpawn&8] &7" + text));
    }

    private void load() {
        data = YamlConfiguration.loadConfiguration(file);
        regions.clear();
        ConfigurationSection all = data.getConfigurationSection("regions");
        if (all == null) return;
        for (String name : all.getKeys(false)) {
            ConfigurationSection c = all.getConfigurationSection(name);
            int[] a = c.getIntegerList("min").stream().mapToInt(i -> i).toArray();
            int[] b = c.getIntegerList("max").stream().mapToInt(i -> i).toArray();
            Region r = new Region(name, c.getString("world"), a, b);
            r.priority = c.getInt("priority");
            r.bypass = c.getBoolean("bypass", true);
            for (Flag f : Flag.values()) r.flags.put(f, c.getBoolean("flags." + f.name()));
            regions.put(name, r);
        }
    }

    void save() {
        data.set("regions", null);
        for (Region r : regions.values()) {
            String p = "regions." + r.name + ".";
            data.set(p + "world", r.world);
            data.set(p + "min", Arrays.stream(r.min).boxed().toList());
            data.set(p + "max", Arrays.stream(r.max).boxed().toList());
            data.set(p + "priority", r.priority);
            data.set(p + "bypass", r.bypass);
            r.flags.forEach((f, v) -> data.set(p + "flags." + f.name(), v));
        }
        try {
            data.save(file);
        } catch (IOException e) {
            getLogger().severe("Nie mozna zapisac data.yml: " + e.getMessage());
        }
    }

    Region regionAt(Location l) {
        return regions.values().stream().filter(r -> r.contains(l))
                .max(Comparator.comparingInt(r -> r.priority)).orElse(null);
    }

    private Location spawnOf(String world) {
        ConfigurationSection c = data.getConfigurationSection("spawns." + world);
        World w = Bukkit.getWorld(world);
        if (c == null || w == null || !c.contains("x")) return null;
        return new Location(w, c.getDouble("x"), c.getDouble("y"), c.getDouble("z"),
                (float) c.getDouble("yaw"), (float) c.getDouble("pitch"));
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (a.length == 0) {
            if (s instanceof Player p && p.hasPermission("spawn.use")) teleport(p);
            else msg(s, "&cNie możesz tego użyć.");
            return true;
        }
        if (!s.hasPermission("spawn.admin")) {
            msg(s, "&cBrak uprawnień.");
            return true;
        }
        switch (a[0].toLowerCase()) {
            case "ustaw" -> {
                if (!(s instanceof Player p)) { msg(s, "&cTylko dla graczy."); return true; }
                Location l = p.getLocation();
                String k = "spawns." + l.getWorld().getName() + ".";
                data.set(k + "x", l.getX());
                data.set(k + "y", l.getY());
                data.set(k + "z", l.getZ());
                data.set(k + "yaw", l.getYaw());
                data.set(k + "pitch", l.getPitch());
                save();
                msg(s, "&aUstawiono spawn w świecie " + l.getWorld().getName());
            }
            case "usun" -> {
                if (a.length < 2 || !data.contains("spawns." + a[1])) {
                    msg(s, "&cPodaj świat, który ma spawn: /spawn usun <swiat>");
                    return true;
                }
                data.set("spawns." + a[1], null);
                save();
                msg(s, "&aUsunięto spawn.");
            }
            case "reload" -> {
                reloadConfig();
                load();
                msg(s, "&aPrzeładowano.");
            }
            case "region" -> region(s, a);
            default -> msg(s, "/spawn [ustaw|usun|reload|region]");
        }
        return true;
    }

    private void region(CommandSender s, String[] a) {
        String sub = a.length > 1 ? a[1].toLowerCase() : "";
        if (sub.equals("lista")) {
            if (regions.isEmpty()) msg(s, "Brak regionów.");
            regions.values().forEach(r -> msg(s, "&b" + r.name + " &7świat: " + r.world
                    + ", priorytet: " + r.priority + ", bypass: " + (r.bypass ? "tak" : "nie")));
            return;
        }
        if (sub.equals("odlacz")) {
            if (!(s instanceof Player p)) { msg(s, "&cTylko dla graczy."); return; }
            data.set("spawns." + p.getWorld().getName() + ".region", null);
            save();
            msg(s, "&aOdłączono region od spawnu.");
            return;
        }
        if (a.length < 3) {
            msg(s, "/spawn region <nowy|flaga|usun|priorytet|polacz|odlacz|lista|bypass>");
            return;
        }
        String name = a[2];
        if (sub.equals("nowy")) {
            create(s, name);
            return;
        }
        Region r = regions.get(name);
        if (r == null) { msg(s, "&cNie ma takiego regionu."); return; }
        switch (sub) {
            case "flaga" -> {
                if (s instanceof Player p) FlagMenu.open(p, r);
                else msg(s, "&cTylko dla graczy.");
            }
            case "usun" -> {
                regions.remove(name);
                ConfigurationSection spawns = data.getConfigurationSection("spawns");
                if (spawns != null) for (String w : spawns.getKeys(false))
                    if (r.name.equalsIgnoreCase(spawns.getString(w + ".region")))
                        spawns.set(w + ".region", null);
                save();
                msg(s, "&aUsunięto region " + r.name);
            }
            case "priorytet" -> {
                try {
                    r.priority = Integer.parseInt(a[3]);
                    save();
                    msg(s, "&aPriorytet: " + r.priority);
                } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
                    msg(s, "&cPodaj liczbę całkowitą.");
                }
            }
            case "polacz" -> {
                if (spawnOf(r.world) == null) { msg(s, "&cNajpierw ustaw spawn w świecie " + r.world); return; }
                data.set("spawns." + r.world + ".region", r.name);
                save();
                msg(s, "&aPołączono spawn z regionem " + r.name);
            }
            case "bypass" -> {
                if (a.length < 4 || !(a[3].equalsIgnoreCase("tak") || a[3].equalsIgnoreCase("nie"))) {
                    msg(s, "&cUżycie: /spawn region bypass <nazwa> <tak/nie>");
                    return;
                }
                r.bypass = a[3].equalsIgnoreCase("tak");
                save();
                msg(s, "&aBypass: " + a[3].toLowerCase());
            }
            default -> msg(s, "&cNieznana komenda.");
        }
    }

    private void create(CommandSender s, String name) {
        if (!(s instanceof Player p)) { msg(s, "&cTylko dla graczy."); return; }
        if (!name.matches("[A-Za-z0-9_-]+")) { msg(s, "&cNazwa: tylko litery, cyfry, _ i -"); return; }
        if (regions.containsKey(name)) { msg(s, "&cTaki region już istnieje."); return; }
        Location[] sel = selections.get(p.getUniqueId());
        if (sel == null || sel[0] == null || sel[1] == null) {
            ItemStack wand = new ItemStack(Material.BLAZE_ROD);
            ItemMeta meta = wand.getItemMeta();
            meta.setDisplayName(ChatColor.AQUA + "Różdżka regionów");
            meta.getPersistentDataContainer().set(wandKey, PersistentDataType.BYTE, (byte) 1);
            wand.setItemMeta(meta);
            p.getInventory().addItem(wand);
            msg(p, "Zaznacz LPM i PPM dwa rogi, potem wpisz komendę jeszcze raz.");
            return;
        }
        if (!sel[0].getWorld().equals(sel[1].getWorld())) { msg(p, "&cRogi są w różnych światach."); return; }
        regions.put(name, new Region(name, sel[0].getWorld().getName(), xyz(sel[0]), xyz(sel[1])));
        selections.remove(p.getUniqueId());
        save();
        msg(p, "&aUtworzono region " + name + " (wszystkie flagi wyłączone).");
    }

    private static int[] xyz(Location l) {
        return new int[]{l.getBlockX(), l.getBlockY(), l.getBlockZ()};
    }

    private void teleport(Player p) {
        String world = p.getWorld().getName();
        if (spawnOf(world) == null) world = Bukkit.getWorlds().get(0).getName();
        Location target = spawnOf(world);
        if (target == null) { msg(p, "&cSpawn nie jest ustawiony."); return; }
        if (teleports.containsKey(p.getUniqueId())) { msg(p, "&cTeleportacja już trwa."); return; }

        Region linked = regions.get(data.getString("spawns." + world + ".region", ""));
        int delay = getConfig().getInt("opoznienie", 3);
        if (delay <= 0 || (linked != null && linked.contains(p.getLocation()))) {
            p.teleport(target);
            msg(p, "&aPrzeteleportowano na spawn.");
            return;
        }
        Location start = p.getLocation();
        msg(p, "Teleport za " + delay + " s, nie ruszaj się.");
        int[] left = {delay * 4};
        teleports.put(p.getUniqueId(), Bukkit.getScheduler().runTaskTimer(this, () -> {
            boolean moved = !p.getWorld().equals(start.getWorld()) || p.getLocation().distanceSquared(start) > 0.25;
            if (moved) msg(p, "&cRuszyłeś się, anulowano.");
            else if (--left[0] > 0) return;
            else {
                p.teleport(target);
                msg(p, "&aPrzeteleportowano na spawn.");
            }
            cancelTeleport(p.getUniqueId());
        }, 5L, 5L));
    }

    void cancelTeleport(UUID id) {
        BukkitTask task = teleports.remove(id);
        if (task != null) task.cancel();
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        if (!s.hasPermission("spawn.admin")) return List.of();
        List<String> out = new ArrayList<>();
        if (a.length == 1) out.addAll(List.of("ustaw", "usun", "reload", "region"));
        else if (a.length == 2 && a[0].equalsIgnoreCase("usun")) Bukkit.getWorlds().forEach(w -> out.add(w.getName()));
        else if (a.length == 2 && a[0].equalsIgnoreCase("region"))
            out.addAll(List.of("nowy", "flaga", "usun", "priorytet", "polacz", "odlacz", "lista", "bypass"));
        else if (a.length == 3 && a[0].equalsIgnoreCase("region")) out.addAll(regions.keySet());
        else if (a.length == 4 && a[1].equalsIgnoreCase("bypass")) out.addAll(List.of("tak", "nie"));
        out.removeIf(x -> !x.toLowerCase().startsWith(a[a.length - 1].toLowerCase()));
        return out;
    }
}
