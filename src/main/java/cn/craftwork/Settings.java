package cn.craftwork;

import java.io.File;
import java.util.*;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;

record Settings(Set<String> enabled,Set<String> worlds,boolean join,
    int limit,int wheatSeconds,int ironSeconds,int capacity,int upgrade,int maxLevel,
    int cycle,int stock,int coal,int light,int cooldown,
    double health,double damage,int rest,int timeout,int minY,int maxY,int mineralChance,
    Map<String,String> cross,Map<String,Shape> recipes) {

    record Shape(String[] rows,Map<Character,Material> keys) {}
    static final Map<String,String> GROUPS=Map.of("farmer","helpers","miner","helpers","wand","magic",
        "lamp","industry","hammer","industry","assembler","industry","stall","trade");
    static final List<String> FEATURES=List.of("farm","helpers","industry","magic","boss","animals","trade","mining","gates");
    boolean on(String id) {return enabled.contains(id);}
    boolean in(World world){return worlds.isEmpty()||worlds.contains(world.getName());}
    static Settings load(File file) throws Exception {
        YamlConfiguration y=new YamlConfiguration();
        y.load(file);
        Set<String> enabled=new HashSet<>();
        for(String key:FEATURES) {
            if(!y.isBoolean("enabled."+key))throw new IllegalArgumentException("缺少 enabled."+key);
            if(y.getBoolean("enabled."+key))enabled.add(key);
        }
        if(!y.isList("worlds")||!y.isBoolean("show-join-tip"))throw new IllegalArgumentException("检查 worlds 和 show-join-tip");
        for (Object name:Objects.requireNonNull(y.getList("worlds")))
            if (!(name instanceof String v)||v.isBlank())throw new IllegalArgumentException("无效世界名");
        Map<String,String> crosses=new LinkedHashMap<>();
        for(String made:Core.CROPS.subList(1,Core.CROPS.size())) {
            String s=y.getString("crosses."+made,"").replace(" ","");
            String[] pair=s.split("\\+",-1);
            if(pair.length!=2||!(Core.CROPS.contains(pair[1])||isItem(pair[1])))
                throw new IllegalArgumentException("无效配对 "+made);
            if(crosses.put(s,made)!=null)throw new IllegalArgumentException("重复配对 "+s);
        }
        Core.validate(crosses);
        Map<String,Shape> recipes=new LinkedHashMap<>();
        Set<String> patterns=new HashSet<>();
        for(String id:List.of("farmer","miner","lamp","wand","hammer","assembler","stall")){
            String base="recipes."+id+".";
            String[] shape=y.getStringList(base+"shape").toArray(String[]::new);
            if(shape.length==0 || shape.length>3 || shape[0].isEmpty()||shape[0].length()>3)
                throw new IllegalArgumentException("图案尺寸 "+id);
            Map<Character,Material> keys=new LinkedHashMap<>();
            StringBuilder flat=new StringBuilder();
            for(String row:shape) {
                if(row.length()!=shape[0].length()||row.isBlank())throw new IllegalArgumentException("图案不规则 "+id);
                for(char letter:row.toCharArray()){
                    if(letter==' '){flat.append(" ,");continue;}
                    String mat=y.getString(base+"keys."+letter,"");
                    if(!Character.isLetter(letter)||!isItem(mat))throw new IllegalArgumentException(id+" 材料有误 "+letter);
                    keys.put(letter,Material.valueOf(mat));
                    flat.append(mat).append(",");
                }
                flat.append("/");
            }
            if(!patterns.add(flat.toString()))throw new IllegalArgumentException("重复图案 "+id);
            recipes.put(id,new Shape(shape,keys));
        }
        int minY=n(y,"mining.min-y",-2048,2048),maxY=n(y,"mining.max-y",-2048,2048);
        if(minY>maxY)throw new IllegalArgumentException("最低矿层不能高于最高矿层");
        return new Settings(Set.copyOf(enabled),Set.copyOf(y.getStringList("worlds")),y.getBoolean("show-join-tip"),
          n(y,"helpers.limit",1,100),n(y,"helpers.wheat-seconds",1,86400),
          n(y,"helpers.iron-seconds",1,86400),n(y,"helpers.capacity",1,512),
          n(y,"helpers.upgrade-cost",1,64),n(y,"helpers.max-level",1,20),
          n(y,"industry.cycle-seconds",1,3600),n(y,"industry.default-stock",1,64),
          n(y,"industry.coal-uses",1,256),n(y,"magic.light-seconds",1,180),
          n(y,"magic.cooldown-seconds",1,60),n(y,"boss.health",5,500),
          n(y,"boss.damage",1,18),n(y,"boss.cooldown-seconds",1,3600),
          n(y,"boss.timeout-seconds",30,600),minY,maxY,n(y,"mining.chance-percent",0,100),Collections.unmodifiableMap(crosses),recipes);
    }
    static boolean isItem(String s) {
        try { Material m=Material.valueOf(s);return !m.isAir()&&m.isItem(); }
        catch(IllegalArgumentException ex){return false;}
    }
    static int n(YamlConfiguration y,String path,int low,int high){
        int value=y.getInt(path);
        if(!y.isInt(path)||value<low||value>high)throw new IllegalArgumentException(path+" 应为 "+low+" 至 "+high);
        return value;
    }
}
