package cn.craftwork;

import java.util.List;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;

/** Shared by lamp routes, machines and encounters. Never load a remote chunk just to inspect it. */
public final class BlockPositions {
    public static final List<BlockFace> HORIZONTAL=List.of(BlockFace.NORTH,BlockFace.SOUTH,BlockFace.WEST,BlockFace.EAST);
    private BlockPositions() {}
    public static String pos(Block b) {
        return b.getWorld().getUID()+":"+b.getX()+":"+b.getY()+":"+b.getZ();
    }
    public static boolean copper(org.bukkit.Material type){
        return switch(type){
            case COPPER_BLOCK,EXPOSED_COPPER,WEATHERED_COPPER,OXIDIZED_COPPER,
                WAXED_COPPER_BLOCK,WAXED_EXPOSED_COPPER,WAXED_WEATHERED_COPPER,WAXED_OXIDIZED_COPPER->true;
            default->false;
        };
    }
    public static boolean loaded(Block b,BlockFace face,int distance) {
        return b.getWorld().isChunkLoaded((b.getX()+face.getModX()*distance)>>4,(b.getZ()+face.getModZ()*distance)>>4);
    }
}
