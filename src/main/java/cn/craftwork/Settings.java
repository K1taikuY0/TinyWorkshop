package cn.craftwork;
import cn.craftwork.rules.Crafting;
import cn.craftwork.rules.Processing;
import cn.craftwork.rules.Breeding;

import java.io.File;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;

public record Settings(Set<String> enabled,Set<String> worlds,boolean join,
    int limit,int campBonus,int wheatSeconds,int ironSeconds,int capacity,int upgrade,int maxLevel,
    int cycle,int stock,int coal,int light,int cooldown,
    double health,double damage,int rest,int timeout,int minY,int maxY,int mineralChance,int wildPercent,
    Breeding breeding,Processing processing,Map<String,Crafting.Shape> recipes,Tower tower,int weeklyGoal) {

    public record Tower(int seconds,int cooldown,int team,int simultaneous,int seals){}
    private static int opt(YamlConfiguration y,String path,int low,int high,int fallback){
        return y.contains(path)?n(y,path,low,high):fallback;
    }

    public boolean recipeEnabled(String id) {
        if(id.equals("depot"))return on("supply");
        if(Helpers.helper(id))return on("helpers");
        return Crafting.PRODUCTS.stream().anyMatch(p -> p.id().equals(id) && on(p.feature()));
    }
    public static final List<String> FEATURES=List.of("farm","helpers","industry","magic","boss","animals","trade","mining","gates");
    public boolean on(String id) {return enabled.contains(id);}
    public boolean in(World world){return worlds.isEmpty()||worlds.contains(world.getName());}
    public static Settings load(File file) throws Exception {
        YamlConfiguration y=new YamlConfiguration();
        y.load(file);
        Set<String> enabled=new HashSet<>();
        for(String key:FEATURES) {
            if(!y.isBoolean("enabled."+key))throw new IllegalArgumentException("缺少 enabled."+key);
            if(y.getBoolean("enabled."+key))enabled.add(key);
        }
        if(y.contains("enabled.supply")&&!y.isBoolean("enabled.supply"))throw new IllegalArgumentException("检查 enabled.supply");
        if(y.getBoolean("enabled.supply",enabled.contains("helpers")))enabled.add("supply");
        for(String key:List.of("tower","market")){
            if(y.contains(key)&&!y.isConfigurationSection(key))throw new IllegalArgumentException("检查 "+key);
            if(y.contains("enabled."+key)&&!y.isBoolean("enabled."+key))throw new IllegalArgumentException("检查 enabled."+key);
            if(y.getBoolean("enabled."+key,true)&&(key.equals("market")||enabled.contains("boss")))enabled.add(key);
        }
        var tower=new Tower(opt(y,"tower.seconds",60,1200,300),opt(y,"tower.cooldown",0,3600,90),
            opt(y,"tower.max-team",1,4,4),opt(y,"tower.simultaneous",1,10,3),opt(y,"tower.normal-seals",1,4,2));
        int limit=n(y,"helpers.limit",1,100);
        int bonus=y.contains("helpers.camp-bonus")?n(y,"helpers.camp-bonus",0,2):limit==3?2:0;
        int wild=y.contains("wild.chance-percent")?n(y,"wild.chance-percent",0,100):8;
        if(y.contains("enabled.wild")&&!y.isBoolean("enabled.wild"))throw new IllegalArgumentException("检查 enabled.wild");
        if(wild>0&&y.getBoolean("enabled.wild",enabled.contains("boss")))enabled.add("wild");
        if(!y.isList("worlds")||!y.isBoolean("show-join-tip"))throw new IllegalArgumentException("检查 worlds 和 show-join-tip");
        for (Object name:Objects.requireNonNull(y.getList("worlds")))
            if (!(name instanceof String v)||v.isBlank())throw new IllegalArgumentException("无效世界名");
        var inputs=new LinkedHashMap<String,String>();
        for(String result:Breeding.CROPS.subList(1,Breeding.CROPS.size()))
            inputs.put(result,y.getString("crosses."+result,""));
        var breeding=new Breeding(inputs,Settings::isItem);
        var recipes=new Crafting.Builder(Settings::isItem);
        for(var product:Crafting.PRODUCTS){
            String base="recipes."+product.id()+".";
            var rows=y.getStringList(base+"shape");
            var keys=new LinkedHashMap<Character,String>();
            for(String row:rows)for(char ch:row.toCharArray())
                if(Character.isLetter(ch))keys.put(ch,y.getString(base+"keys."+ch,""));
            recipes.add(product.id(),rows,keys);
        }
        var processing=Processing.load(
            inputsFor(y,"hammer",Processing.DEFAULT_HAMMER),
            inputsFor(y,"assembler",Processing.DEFAULT_ASSEMBLER),Settings::isItem);
        int minY=n(y,"mining.min-y",-2048,2048),maxY=n(y,"mining.max-y",-2048,2048);
        if(minY>maxY)throw new IllegalArgumentException("最低矿层不能高于最高矿层");
        return new Settings(Set.copyOf(enabled),Set.copyOf(y.getStringList("worlds")),y.getBoolean("show-join-tip"),
          limit,bonus,n(y,"helpers.wheat-seconds",1,86400),
          n(y,"helpers.iron-seconds",1,86400),n(y,"helpers.capacity",1,512),
          n(y,"helpers.upgrade-cost",1,64),n(y,"helpers.max-level",1,20),
          n(y,"industry.cycle-seconds",1,3600),n(y,"industry.default-stock",1,64),
          n(y,"industry.coal-uses",1,256),n(y,"magic.light-seconds",1,180),
          n(y,"magic.cooldown-seconds",1,60),n(y,"boss.health",5,500),
          n(y,"boss.damage",1,18),n(y,"boss.cooldown-seconds",1,3600),
          n(y,"boss.timeout-seconds",30,600),minY,maxY,n(y,"mining.chance-percent",0,100),wild,breeding,processing,recipes.build(),tower,opt(y,"market.weekly-goal",1,10000,12));
    }
    private static List<String> inputsFor(YamlConfiguration y,String id,List<String> fallback) {
        String key="industry.inputs."+id;
        if(y.contains("industry.inputs")&&!y.isConfigurationSection("industry.inputs"))
            throw new IllegalArgumentException("industry.inputs 应为配方表");
        if(!y.contains(key))return fallback;
        var list=y.getList(key);
        if(list==null || list.stream().anyMatch(v -> !(v instanceof String)))
            throw new IllegalArgumentException(key+" 应为材料列表");
        return y.getStringList(key);
    }
    public static boolean isItem(String s) {
        try { Material m=Material.valueOf(s);return !m.isAir()&&m.isItem(); }
        catch(IllegalArgumentException ex){return false;}
    }
    public static int n(YamlConfiguration y,String path,int low,int high){
        int value=y.getInt(path);
        if(!y.isInt(path)||value<low||value>high)throw new IllegalArgumentException(path+" 应为 "+low+" 至 "+high);
        return value;
    }
}
