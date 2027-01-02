package cn.craftwork.adventure;

import cn.craftwork.BlockPositions;
import java.util.*;
import org.bukkit.*;
import org.bukkit.block.*;

/** Copper ages in place. All eight full blocks remain valid, with or without wax. */
final class TowerSite {
    static final List<BlockFace> FACES=List.of(BlockFace.NORTH,BlockFace.EAST,BlockFace.SOUTH,BlockFace.WEST);
    static final List<String> NAMES=List.of("北","东","南","西");
    final Block bell;
    final String id;
    final Location center;
    TowerSite(Block bell){
        this.bell=bell;id=BlockPositions.pos(bell);center=bell.getLocation().clone().add(.5,0,.5);
    }
    boolean loaded(){return bell.getWorld().isChunkLoaded(bell.getX()>>4,bell.getZ()>>4);}
    boolean near(Location loc,int distance){
        return center.getWorld().equals(loc.getWorld())&&loc.distanceSquared(center)<=distance*distance;
    }
    Location lamp(int side){
        var face=FACES.get(side);return center.clone().add(2*face.getModX(),0,2*face.getModZ());
    }
    boolean touches(Location location,int side){
        if(!near(location,5))return false;
        var point=lamp(side);
        double x=point.getX()-location.getX(),z=point.getZ()-location.getZ();
        return x*x+z*z<=2.25&&Math.abs(point.getY()-location.getY())<=1.55;
    }
    String issue(){
        if(!loaded())return "灯塔所在区块未载入";
        if(bell.getType()!=Material.BELL)return "正中放一口钟";
        if(bell.getY()<bell.getWorld().getMinHeight()+2||bell.getY()>bell.getWorld().getMaxHeight()-3)return "换一片平地，留出上下空间";
        if(!BlockPositions.copper(bell.getRelative(0,-1,0).getType()))return "在钟正下方放铜块";
        for(int i=0;i<4;i++){
            var side=FACES.get(i);
            if(!BlockPositions.loaded(bell,side,2))return "请先靠近"+NAMES.get(i)+"灯";
            var top=bell.getRelative(side,2);
            var base=top.getRelative(0,-1,0);
            String at=NAMES.get(i)+"侧 "+top.getX()+" / "+top.getZ();
            if(base.getType()!=Material.STONE_BRICKS)return at+" 高 "+base.getY()+" 放石砖";
            if(top.getType()!=Material.LANTERN)return at+" 高 "+top.getY()+" 放灯笼";
        }
        return "";
    }
    private static boolean ground(Material m){
        return m.isSolid()&&m.isOccluding()&&m!=Material.MAGMA_BLOCK&&m!=Material.CACTUS;
    }
    List<Location> spawns(){
        if(!loaded())return List.of();
        var result=new ArrayList<Location>();
        var world=bell.getWorld();
        for(var face:FACES)for(int offset:new int[]{0,2,-2}){
            int x=bell.getX()+face.getModX()*6+face.getModZ()*offset;
            int z=bell.getZ()+face.getModZ()*6+face.getModX()*offset;
            if(!world.isChunkLoaded(x>>4,z>>4))continue;
            for(int y=bell.getY();y>=bell.getY()-1;y--){
                var b=world.getBlockAt(x,y,z);
                if(ground(b.getRelative(0,-1,0).getType())&&b.getType().isAir()
                    &&b.getRelative(0,1,0).getType().isAir()&&b.getRelative(0,2,0).getType().isAir()){
                    result.add(b.getLocation().clone().add(.5,0,.5));break;
                }
            }
        }
        return result;
    }
}
