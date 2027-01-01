package cn.craftwork.magic;

import cn.craftwork.*;
import static cn.craftwork.OfflineTest.*;
import cn.craftwork.rules.Breeding;
import cn.craftwork.rules.Production;

import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.mockbukkit.mockbukkit.ServerMock;
import org.mockbukkit.mockbukkit.entity.PlayerMock;
import org.mockbukkit.mockbukkit.world.WorldMock;
import org.bukkit.*;
import org.bukkit.block.*;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.*;
import org.bukkit.inventory.*;
import org.bukkit.event.inventory.*;
import cn.craftwork.adventure.*;
import cn.craftwork.industry.*;
import cn.craftwork.magic.*;
import cn.craftwork.farm.*;
import cn.craftwork.guide.*;
import cn.craftwork.guide.Paths;
import org.bukkit.event.player.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffectType;
import java.nio.file.*;
import java.util.*;
import static cn.craftwork.Items.*;

public final class MagicCases {
    public static void ready(){magic.magic.cooldowns.clear();}
    public static void wandAndTaggedItems(){
        use(p,site(),make("wand"),false);
        assertTrue(p.hasPotionEffect(PotionEffectType.NIGHT_VISION));

        var lan=site();lan.setType(Material.LANTERN);use(p,lan,make("wand"),false);
        assertTrue(magic.magic.lights.containsKey(BlockPositions.pos(lan)));
        use(p,lan,make("wand"),true);assertFalse(magic.magic.lights.containsKey(BlockPositions.pos(lan)));
    }
    public static void markerPersistenceAndConfigWithQuickPlay() throws Exception{
        var lantern=site();lantern.setType(Material.LANTERN);
        use(friend,lantern,make("wand"),false);
        magic.magic.lights.clear();magic.magic.restore(lantern.getChunk());
        assertTrue(magic.magic.lights.containsKey(BlockPositions.pos(lantern)));
        use(friend,lantern,make("wand"),true);
        magic.magic.restore(lantern.getChunk());
        assertFalse(magic.magic.lights.containsKey(BlockPositions.pos(lantern)));
        var path=new java.io.File(w.getDataFolder(),"config.yml").toPath();
        String original=Files.readString(path);
        var stream=OfflineTest.class.getResourceAsStream("/quick.yml");
        assertNotNull(stream);
        try(stream){
            Files.write(path,stream.readAllBytes());reload();
            assertEquals(5,w.cfg.wheatSeconds());assertEquals(10,w.cfg.ironSeconds());
            assertEquals(2,w.cfg.cycle());assertEquals(7,active());
        }finally{Files.writeString(path,original);reload();}
    }

    public static void ward(){
        var owner=server.addPlayer("Lightkeeper");var pal=server.addPlayer("Ally");var far=server.addPlayer("Farther");ticks(2);
        var fire=world.getBlockAt(92,70,150);fire.getChunk().load();
        fire.setType(Material.CAMPFIRE);
        var data=(org.bukkit.block.data.Lightable)fire.getBlockData();data.setLit(true);fire.setBlockData(data);
        owner.teleport(fire.getLocation().clone().add(1,0,1));pal.teleport(fire.getLocation().clone().add(4,0,0));
        far.teleport(fire.getLocation().clone().add(11,0,0));
        for(var side:BlockPositions.HORIZONTAL){
            var lantern=fire.getRelative(side,2);lantern.getChunk().load();lantern.setType(Material.LANTERN);
            if(side!=BlockFace.NORTH)use(owner,lantern,make("wand"),false);
        }
        use(owner,fire,make("wand"),false);assertFalse(w.done(owner,"ward"));assertFalse(pal.hasPotionEffect(PotionEffectType.REGENERATION));
        use(owner,fire.getRelative(BlockFace.NORTH,2),make("wand"),false);
        use(owner,fire,make("wand"),false);assertTrue(w.done(owner,"ward"));
        assertTrue(pal.hasPotionEffect(PotionEffectType.REGENERATION));assertFalse(far.hasPotionEffect(PotionEffectType.REGENERATION));
        pal.removePotionEffect(PotionEffectType.REGENERATION);use(owner,fire,make("wand"),false);
        assertFalse(pal.hasPotionEffect(PotionEffectType.REGENERATION));
    }
}
