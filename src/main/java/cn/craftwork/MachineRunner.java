package cn.craftwork;

import cn.craftwork.rules.Processing;
import cn.craftwork.rules.Production;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.block.*;
import org.bukkit.inventory.Inventory;
import static cn.craftwork.Items.*;

/** Paper adapter. Inspect inventories and multiblock links, then apply a complete plan on the main thread. */
final class MachineRunner {
    private final Stations stations;

    MachineRunner(Stations stations) { this.stations = stations; }

    void run(Stations.Node machine, Block block, Settings settings) {
        if (!(block.getState() instanceof Barrel barrel)) return;
        var recipe = settings.processing().forMachine(machine.kind);
        Inventory inventory = barrel.getInventory();
        var slots = new ArrayList<Processing.Slot>();
        int stock = 0;
        var contents = inventory.getStorageContents();
        for (int i=0; i<contents.length; i++) {
            var item = contents[i];
            if (item == null || item.getType().isAir()) continue;
            if (machine.limit > 0 && id(item).equals(recipe.output())) stock += item.getAmount();
            String material = item.getType().name();
            if (recipe.ingredients().containsKey(material) && plain(item,item.getType()))
                slots.add(new Processing.Slot(i, material, item.getAmount()));
        }
        if (machine.limit > 0 && !Production.needsOutput(machine.limit, stock, poweredByRedstone(block))) return;
        var cost = recipe.reserve(slots);
        if (cost.isEmpty()) return;
        var result = make(recipe.output());
        if (room(inventory, result) == 0) return;
        boolean ready = recipe.usesShaft()
                ? useLinkedPower(machine, block, settings.coal())
                : useCharge(machine, inventory, settings.coal());
        if (!ready) return;
        cost.get().forEach((index, count) -> consume(inventory, index, count));
        inventory.addItem(result);
    }

    private static boolean poweredByRedstone(Block block) {
        for (var side : BlockPositions.HORIZONTAL) {
            if (BlockPositions.loaded(block,side,1) && block.getRelative(side).getType()==Material.REDSTONE_BLOCK)
                return true;
        }
        return block.getRelative(BlockFace.UP).getType()==Material.REDSTONE_BLOCK
                || block.getRelative(BlockFace.DOWN).getType()==Material.REDSTONE_BLOCK;
    }

    private boolean useLinkedPower(Stations.Node machine, Block block, int uses) {
        for (var face : BlockPositions.HORIZONTAL) {
            if (!BlockPositions.loaded(block,face,1) || !BlockPositions.loaded(block,face,2)
                    || !Stations.isShaft(block.getRelative(face))) continue;
            Block other = block.getRelative(face,2);
            var source = stations.find(other);
            if (source!=null && source.owner.equals(machine.owner) && source.kind.equals("hammer")
                    && other.getState() instanceof Barrel barrel && useCharge(source,barrel.getInventory(),uses))
                return true;
        }
        return false;
    }

    private boolean useCharge(Stations.Node source, Inventory bin, int uses) {
        int fuel = source.charge == 0 ? findFuel(bin) : -1;
        var cycle = Production.planCycle(source.charge, uses, fuel != -1);
        if (cycle.isEmpty()) return false;
        if (cycle.get().consumeFuel()) consume(bin, fuel, 1);
        source.charge = cycle.get().remainingCharge();
        stations.dirty = true;
        return true;
    }

    private static int findFuel(Inventory bin) {
        var contents = bin.getStorageContents();
        for (var fuel : List.of(Material.COAL, Material.CHARCOAL))
            for (int i=0; i<contents.length; i++) if (plain(contents[i],fuel)) return i;
        return -1;
    }

    private static void consume(Inventory inventory, int slot, int amount) {
        var stack = Objects.requireNonNull(inventory.getItem(slot));
        if (stack.getAmount() == amount) inventory.setItem(slot, null);
        else {
            stack.setAmount(stack.getAmount() - amount);
            inventory.setItem(slot, stack);
        }
    }
}
