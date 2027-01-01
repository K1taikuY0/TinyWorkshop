package cn.craftwork;

import java.util.List;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/** Snapshot-only interface for the optional industry UI. Nothing exposes the machine's inventory. */
public interface WorkshopView {
    record Entry(Material icon, String title, String position, String state, String hint) {}
    List<Entry> entries(Player owner);
    int collect(Player owner);
    default boolean inspect(Player viewer,org.bukkit.block.Block block){return false;}
}
