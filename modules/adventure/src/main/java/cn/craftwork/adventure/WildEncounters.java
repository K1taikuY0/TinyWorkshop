package cn.craftwork.adventure;

import cn.craftwork.*;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import static cn.craftwork.Items.*;
import static net.kyori.adventure.text.format.NamedTextColor.*;

/** Distinct tells and counters on existing natural spawns. No extra spawn tasks or terrain changes. */
final class WildEncounters implements Listener {
    enum Type {
        FIELD(EntityType.ZOMBIE,"麦秆守夜人","潜行近战","潜行使用近战武器，避开秸秆护甲",Material.SUNFLOWER),
        CINDER(EntityType.SPIDER,"炭壳蛛","引到亮处","带到亮度 9 以上的位置再打",Material.COPPER_INGOT),
        BEACH(EntityType.DROWNED,"潮声斥候","引它上岸","等它脱离水面再攻击",Material.LILY_PAD);
        final EntityType source;
        final String label,hint,play;
        final Material loot;
        Type(EntityType source,String label,String hint,String play,Material loot){
            this.source=source;this.label=label;this.hint=hint;this.play=play;this.loot=loot;
        }
        boolean counter(Player p,Entity mob,boolean melee){
            return switch(this){
                case FIELD -> melee&&p.isSneaking();
                case CINDER -> mob.getLocation().getBlock().getLightLevel()>=9;
                case BEACH -> !mob.isInWater();
            };
        }
    }
    private static final NamespacedKey KIND=key("wild_kind");
    private final Workshop core;
    WildEncounters(Workshop core){this.core=core;}
    private Type get(Entity entity){
        if(!core.on("wild")||!core.cfg.in(entity.getWorld()))return null;
        String id=entity.getPersistentDataContainer().get(KIND,PersistentDataType.STRING);
        if(id!=null)for(var type:Type.values())if(type.name().equals(id)&&entity.getType()==type.source)return type;
        return null;
    }
    @EventHandler(ignoreCancelled=true,priority=EventPriority.HIGH)
    public void spawn(CreatureSpawnEvent e){
        if(e.getSpawnReason()!=CreatureSpawnEvent.SpawnReason.NATURAL||!core.on("wild"))return;
        if(ThreadLocalRandom.current().nextInt(100)>=core.cfg.wildPercent())return;
        var mob=e.getEntity();
        if(!core.cfg.in(mob.getWorld())||mob.customName()!=null||mob.getPersistentDataContainer().has(KIND))return;
        for(var type:Type.values())if(type.source==mob.getType()){
            mob.getPersistentDataContainer().set(KIND,PersistentDataType.STRING,type.name());
            mob.customName(text(type.label+" · "+type.hint,GOLD));
            mob.setCustomNameVisible(true);
            if(mob instanceof Mob creature)creature.setPersistenceRequired(false);
            break;
        }
    }
    @EventHandler(ignoreCancelled=true,priority=EventPriority.HIGH)
    public void hit(EntityDamageByEntityEvent e){
        if(!(e.getEntity() instanceof Monster))return;
        Type type=get(e.getEntity());if(type==null)return;
        var source=e.getDamager();
        boolean melee=source instanceof Player;
        if(source instanceof Projectile arrow&&arrow.getShooter() instanceof Player p)source=p;
        if(!(source instanceof Player p))return;
        if(type.counter(p,e.getEntity(),melee)){
            e.setDamage(e.getDamage()*1.5);tip(p,type.label+" · 抓住弱点，伤害提高一半");
        }else tip(p,type.label+" · "+type.hint);
    }
    @EventHandler(ignoreCancelled=true)
    public void loot(EntityDeathEvent e){
        if(!(e.getEntity() instanceof Monster))return;
        Type type=get(e.getEntity());var p=e.getEntity().getKiller();
        if(type==null||p==null||p.getGameMode()!=GameMode.SURVIVAL)return;
        e.getDrops().add(ItemStack.of(type.loot));
        tip(p,type.label+" · 额外掉落"+name(type.loot.name()));
    }
    void panel(Player p){
        List<Panel.Button> buttons=new ArrayList<>();
        int slot=20;
        for(var type:Type.values()){
            String base=switch(type){case FIELD->"僵尸";case CINDER->"蜘蛛";case BEACH->"溺尸";};
            buttons.add(new Panel.Button(slot,type.loot,"wild_"+type.name().toLowerCase(Locale.ROOT),type.label,
                List.of("自然出现的"+base+" · "+core.cfg.wildPercent()+"% 变体",type.play,
                    "命中弱点伤害提高 50%","生存击杀额外掉落 "+name(type.loot.name())+" × 1"),null));
            slot+=2;
        }
        if(core.panel().isPresent())core.panel().orElseThrow().show(p,"野外图鉴 · 三种遭遇",buttons);
        else for(var type:Type.values())msg(p,type.label+" · "+type.play+" · 额外掉落"+name(type.loot.name()));
    }
}
