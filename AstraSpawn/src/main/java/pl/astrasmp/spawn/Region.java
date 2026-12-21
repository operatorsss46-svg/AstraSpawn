package pl.astrasmp.spawn;

import org.bukkit.Location;
import java.util.EnumMap;

public class Region {
    public final String name, world;
    public final int[] min = new int[3], max = new int[3];
    public int priority = 0;
    public boolean bypass = true;
    public final EnumMap<Flag, Boolean> flags = new EnumMap<>(Flag.class);

    public Region(String name, String world, int[] a, int[] b) {
        this.name = name;
        this.world = world;
        for (int i = 0; i < 3; i++) {
            min[i] = Math.min(a[i], b[i]);
            max[i] = Math.max(a[i], b[i]);
        }
        for (Flag f : Flag.values()) flags.put(f, false);
    }

    public boolean contains(Location l) {
        if (l.getWorld() == null || !l.getWorld().getName().equals(world)) return false;
        int x = l.getBlockX(), y = l.getBlockY(), z = l.getBlockZ();
        return x >= min[0] && x <= max[0] && y >= min[1] && y <= max[1] && z >= min[2] && z <= max[2];
    }
}
