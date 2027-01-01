package cn.craftwork;

import java.util.List;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;

/** Shared by lamp routes, machines and encounters. Never load a remote chunk just to inspect it. */
final class BlockPositions {
    static final List<BlockFace> HORIZONTAL=List.of(BlockFace.NORTH,BlockFace.SOUTH,BlockFace.WEST,BlockFace.EAST);
    private BlockPositions() {}
    static String pos(Block b) {
        return b.getWorld().getUID()+":"+b.getX()+":"+b.getY()+":"+b.getZ();
    }
    static boolean loaded(Block b,BlockFace face,int distance) {
        return b.getWorld().isChunkLoaded((b.getX()+face.getModX()*distance)>>4,(b.getZ()+face.getModZ()*distance)>>4);
    }
}
