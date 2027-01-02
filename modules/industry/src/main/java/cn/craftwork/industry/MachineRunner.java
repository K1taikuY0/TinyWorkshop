package cn.craftwork.industry;

import cn.craftwork.*;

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
        evaluate(machine, block, settings, true);
    }
    String status(Stations.Node machine, Block block, Settings settings) {
        return evaluate(machine, block, settings, false);
    }

    private String evaluate(Stations.Node machine, Block block, Settings settings, boolean run) {
        if (!(block.getState() instanceof Barrel barrel)) return "找不到工位";
        if (!settings.on("industry")) return "工业已暂停";
        boolean assembler=machine.kind.equals("assembler");
        var recipe=assembler?machine.plan.recipe(settings):settings.processing().hammer();
        boolean linked=assembler&&!machine.supply.isEmpty();
        var source=linked?stations.depots.linked(machine,block):barrel;
        if(source==null)return "补给柜断开 · 恢复原柜或手动解绑";
        Inventory inventory = source.getInventory();
        var slots = new ArrayList<Processing.Slot>();
        int stock = 0;
        boolean capped=assembler&&machine.limit>0&&machine.plan!=Assembly.LAMP;
        var model=capped?machine.plan.product():null;
        var contents = inventory.getStorageContents();
        for (int i=0; i<contents.length; i++) {
            var item = contents[i];
            if (item == null || item.getType().isAir()) continue;
            if (machine.limit > 0 && (capped?item.isSimilar(model):id(item).equals(recipe.output()))) stock += item.getAmount();
            String material = item.getType().name();
            if (recipe.ingredients().containsKey(material) && plain(item,item.getType()))
                slots.add(new Processing.Slot(i, material, item.getAmount()));
        }
        if(capped&&stock+machine.plan.count>machine.limit)return "整批将超上限 · "+stock+"/"+machine.limit;
        if (machine.limit>0 && stock>=machine.limit) return "常备已满 · "+stock+"/"+machine.limit;
        if (!capped && machine.limit>0 && !poweredByRedstone(block)) return "装配机旁缺红石块";
        var cost=recipe.reserve(slots);
        if (cost.isEmpty()) {
            if (run) return "";
            for (var part : recipe.ingredients().entrySet()) {
                int have=slots.stream().filter(a->a.material().equals(part.getKey())).mapToInt(Processing.Slot::count).sum();
                if (have < part.getValue()) return "还差 "+(part.getValue()-have)+" 份"+name(part.getKey());
            }
            return "缺原料";
        }
        var result=assembler?machine.plan.product():make(recipe.output());
        if (room(inventory,result)<result.getAmount()) return "出货格已满";
        String wait=recipe.usesShaft()
            ? linkedPower(machine,block,settings.coal(),run)
            : charge(machine,inventory,settings.coal(),run);
        if (wait!=null) return wait;
        if (!run) return "就绪 · 每 "+settings.cycle()+" 秒一轮";
        cost.get().forEach((index,count)->consume(inventory,index,count));
        put(inventory,result,result.getAmount());
        var p=org.bukkit.Bukkit.getPlayer(machine.owner);
        if (p!=null && p.getWorld().equals(block.getWorld())){
            stations.plugin.achieve(p,!assembler?"forge":machine.plan==Assembly.LAMP?"assemble":"supplies");
            if(linked)stations.plugin.achieve(p,"linked_batch");
            if (recipe.usesShaft()&&!capped&&machine.limit>0)stations.plugin.achieve(p,"restock");
        }
        return "完成";
    }

    private static boolean poweredByRedstone(Block block) {
        for (var side : BlockPositions.HORIZONTAL) {
            if (BlockPositions.loaded(block,side,1) && block.getRelative(side).getType()==Material.REDSTONE_BLOCK)
                return true;
        }
        return block.getRelative(BlockFace.UP).getType()==Material.REDSTONE_BLOCK
                || block.getRelative(BlockFace.DOWN).getType()==Material.REDSTONE_BLOCK;
    }

    private String linkedPower(Stations.Node machine, Block block, int uses, boolean run) {
        String reason="缺主轴 · 三件水平相邻";
        for (var face : BlockPositions.HORIZONTAL) {
            if (!BlockPositions.loaded(block,face,1) || !BlockPositions.loaded(block,face,2)
                    || !Stations.isShaft(block.getRelative(face))) continue;
            Block other=block.getRelative(face,2);
            var source=stations.find(other);
            if (source==null || !source.kind.equals("hammer")) {reason="主轴另一端缺蒸汽锤";continue;}
            if (!source.owner.equals(machine.owner)) {reason="锤和装配机需同一人放置";continue;}
            if (other.getState() instanceof Barrel barrel) {
                reason=charge(source,barrel.getInventory(),uses,run);
                if (reason==null)return null;
            }
        }
        return reason;
    }
    private String charge(Stations.Node source, Inventory bin, int uses, boolean run) {
        if(source.solar>=Solar.COST){
            if(run){
                source.solar-=Solar.COST;stations.dirty=true;
                var owner=org.bukkit.Bukkit.getPlayer(source.owner);
                var site=source.block();
                if(owner!=null&&site!=null&&owner.getWorld().equals(site.getWorld()))stations.plugin.achieve(owner,"solar");
            }
            return null;
        }
        int fuel=source.charge==0?findFuel(bin):-1;
        var cycle=Production.planCycle(source.charge,uses,fuel!=-1);
        if (cycle.isEmpty())return "蒸汽锤缺煤或木炭";
        if (run){
            if(cycle.get().consumeFuel())consume(bin,fuel,1);
            source.charge=cycle.get().remainingCharge();
            stations.dirty=true;
        }
        return null;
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
