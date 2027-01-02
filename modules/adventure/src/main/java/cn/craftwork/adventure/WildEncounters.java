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
        BEACH(EntityType.DROWNED,"潮声斥候","引它上岸","等它脱离水面再攻击",Material.LILY_PAD),
        RANGER(EntityType.SKELETON,"断弦猎手","贴身近战","三格内近战，别给它拉开距离",Material.ARROW),
        DUNE(EntityType.HUSK,"砂砾卫兵","冲刺近战","疾跑接近，趁它转身时近战",Material.IRON_INGOT),
        THORN(EntityType.CREEPER,"荆棘潜伏者","六格外远射","在六格外射击，留出爆炸距离",Material.GUNPOWDER),
        FROST(EntityType.STRAY,"霜原游侠","副手持盾","副手拿盾，再用主手还击",Material.PRISMARINE_SHARD),
        MOON(EntityType.ENDERMAN,"月影旅人","佩戴南瓜","戴上雕刻南瓜后再近战",Material.AMETHYST_SHARD);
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
                case RANGER -> melee&&p.getLocation().distanceSquared(mob.getLocation())<=9;
                case DUNE -> melee&&p.isSprinting();
                case THORN -> !melee&&p.getWorld().equals(mob.getWorld())&&p.getLocation().distanceSquared(mob.getLocation())>=36;
                case FROST -> p.getInventory().getItemInOffHand().getType()==Material.SHIELD;
                case MOON -> melee&&p.getInventory().getHelmet()!=null&&p.getInventory().getHelmet().getType()==Material.CARVED_PUMPKIN;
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
        int count=defeated(p,type);
        p.getPersistentDataContainer().set(record(type),PersistentDataType.INTEGER,count+1);
        if(count==0){
            int n=seen(p);
            msg(p,"野外图鉴 · "+type.label+"  "+n+"/"+Type.values().length+
                (n==4?" · 解锁巡猎弓改装":n==Type.values().length?" · 全图鉴完成":""));
            if(n>=4)core.achieve(p,"hunter");
            if(n==Type.values().length){
                core.achieve(p,"bestiary");msg(p,"图鉴集齐 · 经验 +150"+Guild.earn(core,p,8));p.giveExp(150);
            }
        }
        tip(p,type.label+" · 额外掉落"+name(type.loot.name()));
    }
    static NamespacedKey record(Type t){return key("slain_"+t.name().toLowerCase(Locale.ROOT));}
    static int defeated(Player p,Type t){return p.getPersistentDataContainer().getOrDefault(record(t),PersistentDataType.INTEGER,0);}
    static int seen(Player p){return (int)Arrays.stream(Type.values()).filter(t->defeated(p,t)>0).count();}
    void panel(Player p){page(p,0);}
    void page(Player p,int page){
        if(!core.on("wild")||!core.cfg.in(p.getWorld()))return;
        List<Panel.Button> buttons=new ArrayList<>();
        String title="野外图鉴 · "+seen(p)+"/"+Type.values().length;
        buttons.add(new Panel.Button(4,Material.SPYGLASS,"wild_progress",page==0?"平原与海岸":"沙漠、雪原与夜色",
            List.of("自然出现时 "+core.cfg.wildPercent()+"% 变体，击中弱点增伤 50%","击败四种解锁巡猎弓，集齐获经验"+(core.on("market")?"与 8 券":"")),null));
        for(int i=0;i<4;i++){
            var type=Type.values()[page*4+i];
            String base=switch(type){
                case FIELD->"僵尸";case CINDER->"蜘蛛";case BEACH->"溺尸";case RANGER->"骷髅";
                case DUNE->"尸壳";case THORN->"苦力怕";case FROST->"流浪者";case MOON->"末影人";
            };
            int n=defeated(p,type);
            buttons.add(new Panel.Button(19+i*2,type.loot,"wild_"+type.name().toLowerCase(Locale.ROOT),type.label+(n>0?" ✓ "+n+" 次":""),
                List.of(base+" · "+type.play,"额外掉落"+name(type.loot.name())),null));
        }
        buttons.add(new Panel.Button(29,Material.ARROW,"wild_page",page==0?"下一页 · 2/2":"上一页 · 1/2",List.of(),()->page(p,1-page)));
        buttons.add(new Panel.Button(33,Material.BOW,"armory","远征装备",List.of(),()->core.dispatch(p,"armory")));
        if(core.panel().isPresent())core.panel().orElseThrow().show(p,title,buttons);
        else for(var type:Type.values())msg(p,type.label+" · "+type.play+" · 额外掉落"+name(type.loot.name()));
    }
}
