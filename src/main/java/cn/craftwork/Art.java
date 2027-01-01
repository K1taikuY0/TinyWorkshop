package cn.craftwork;

import java.util.*;
import java.io.File;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.meta.ItemMeta;

/** Opt-in only. Missing mappings always leave the original material model intact. */
public final class Art {
    private static Map<String,NamespacedKey> active=Map.of();
    private Art(){}
    public static Map<String,NamespacedKey> load(File file) throws Exception {
        if(!file.isFile())return Map.of();
        var config=new YamlConfiguration();
        config.load(file);
        var out=new LinkedHashMap<String,NamespacedKey>();
        for(String id:config.getKeys(false)){
            String path=config.getString(id,"").trim();
            if(path.isEmpty())continue;
            var key=NamespacedKey.fromString(path);
            if(key==null||!path.contains(":"))throw new IllegalArgumentException("资源名格式错误 "+id);
            out.put(id,key);
        }
        return Map.copyOf(out);
    }
    static Map<String,NamespacedKey> replace(Map<String,NamespacedKey> next){
        var previous=active;active=next;return previous;
    }
    public static void apply(ItemMeta meta,String id){
        var key=active.get(id.split(":",2)[0]);
        if(key!=null)meta.setItemModel(key);
    }
}
