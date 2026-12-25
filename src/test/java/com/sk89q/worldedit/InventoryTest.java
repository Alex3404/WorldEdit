package com.sk89q.worldedit;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.io.FileWriter;
import java.io.Writer;
import org.junit.Before;
import org.junit.Test;
import com.sk89q.worldedit.blocks.BlockID;
import com.sk89q.worldedit.tools.AreaPickaxe;
import com.sk89q.worldedit.tools.FloatingTreeRemover;
import com.sk89q.worldedit.tools.FloodFillTool;
import com.sk89q.worldedit.tools.RecursivePickaxe;
import com.sk89q.worldedit.patterns.SingleBlockPattern;
import com.sk89q.worldedit.blocks.BaseBlock;
import com.sk89q.worldedit.tools.BlockTool;

public class InventoryTest {
    private final TestPlayer player = new TestPlayer();

    @Before
    public void useInventory() {
        player.config.useInventory = true;
        player.inventory.put(BlockID.STONE, 10);
    }

    private void click(BlockTool tool) {
        tool.actPrimary(player.we.getServer(), player.config, player,
                player.we.getSession(player), new WorldVector(player.world, 0, 10, 0));
    }

    @Test
    public void setUndoRedoMoveBlocksBetweenWorldAndInventory() {
        player.inventory.put(BlockID.COBBLESTONE, 10);
        player.select("0,10,0", "2,10,0");
        player.run("//set cobblestone");
        assertEquals(7, player.carried(BlockID.COBBLESTONE));
        player.run("//undo");
        assertEquals(10, player.carried(BlockID.COBBLESTONE));
        player.run("//redo");
        assertEquals(7, player.carried(BlockID.COBBLESTONE));
    }

    @Test
    public void floodFillSpendsBlocks() {
        player.fake.put(0, 10, 0, BlockID.DIRT, 0);
        click(new FloodFillTool(2, new SingleBlockPattern(new BaseBlock(BlockID.STONE))));
        assertEquals(9, player.carried(BlockID.STONE));
    }

    @Test
    public void treeRemoverGivesBlocksBack() {
        player.fake.put(0, 10, 0, BlockID.LOG, 0);
        click(new FloatingTreeRemover());
        assertEquals(1, player.carried(BlockID.LOG));
    }

    @Test
    public void pickaxesGiveEachBlockOnlyOnce() {
        for (BlockTool tool : new BlockTool[] { new AreaPickaxe(1), new RecursivePickaxe(1) }) {
            for (boolean drops : new boolean[] { false, true }) {
                player.config.superPickaxeManyDrop = drops;
                player.inventory.clear();
                player.fake.dropped.clear();
                player.fake.put(0, 10, 0, BlockID.DIRT, 0);

                click(tool);

                String which = tool.getClass().getSimpleName() + " drops=" + drops;
                assertEquals(which, 1, player.carried(BlockID.DIRT) + player.fake.dropped.size());
            }
        }
    }

    @Test
    public void scriptsSpendBlocks() throws Exception {
        File script = File.createTempFile("place", ".js");
        script.deleteOnExit();
        Writer writer = new FileWriter(script);
        writer.write("importPackage(Packages.com.sk89q.worldedit);"
                + "context.remember().setBlock(new Vector(0, 10, 0), context.getBlock('stone'));");
        writer.close();

        player.we.runScript(player, script, new String[0]);

        assertEquals(player.messages.toString(), 9, player.carried(BlockID.STONE));
    }
}
