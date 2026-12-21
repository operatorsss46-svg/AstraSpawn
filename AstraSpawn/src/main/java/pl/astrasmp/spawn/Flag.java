package pl.astrasmp.spawn;

import org.bukkit.Material;

public enum Flag {
    PVP("PvP", Material.IRON_SWORD),
    BUDOWANIE("Budowanie", Material.BRICKS),
    NISZCZENIE("Niszczenie", Material.IRON_PICKAXE),
    INTERAKCJA("Interakcja", Material.LEVER),
    OBRAZENIA("Obrażenia", Material.APPLE),
    GLOD("Głód", Material.BREAD),
    MOBY("Spawn potworów", Material.ZOMBIE_HEAD),
    WYRZUCANIE("Wyrzucanie itemów", Material.DROPPER),
    PODNOSZENIE("Podnoszenie itemów", Material.HOPPER),
    WYBUCHY("Niszczenie przez wybuchy", Material.TNT);

    public final String label;
    public final Material icon;

    Flag(String label, Material icon) {
        this.label = label;
        this.icon = icon;
    }
}
