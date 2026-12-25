package com.sk89q.worldedit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import com.sk89q.worldedit.blocks.BaseBlock;
import com.sk89q.worldedit.blocks.BaseItemStack;
import com.sk89q.worldedit.blocks.BlockID;
import com.sk89q.worldedit.blocks.ChestBlock;
import com.sk89q.worldedit.masks.BlockTypeMask;
import com.sk89q.worldedit.tools.BrushTool;
import com.sk89q.worldedit.tools.FloatingTreeRemover;

public class WorldSafetyTest {
    private final TestPlayer player = new TestPlayer();

    /** A block in the same chunk as the selection, but outside it. */
    private void regenWithNeighbour() {
        player.fake.put(8, 10, 8, BlockID.STONE, 0);
        player.fake.put(0, 10, 0, BlockID.STONE, 0);
        player.select("0,10,0", "1,10,1");
        player.run("//regen");
        assertEquals("selection", BlockID.AIR, player.fake.type(0, 10, 0));
        assertEquals("neighbour", BlockID.STONE, player.fake.type(8, 10, 8));
    }

    @Test
    public void regenKeepsNeighboursWithAGlobalMask() {
        player.run("/gmask dirt");
        regenWithNeighbour();
    }

    @Test
    public void regenKeepsNeighboursWithAnEmptyInventory() {
        player.config.useInventory = true;
        regenWithNeighbour();
    }

    private void brushClick() throws Exception {
        player.lookingAt = new WorldVector(player.world, 0, 10, 0);
        BrushTool brush = player.we.getSession(player).getBrushTool(player.itemInHand);
        brush.actPrimary(player.we.getServer(), player.config, player,
                player.we.getSession(player));
    }

    @Test
    public void brushWorksWithAGlobalMask() throws Exception {
        player.run("/gmask stone");
        player.fake.put(0, 10, 0, BlockID.STONE, 0);
        player.run("/br sphere dirt 1");
        brushClick();
        assertEquals(BlockID.DIRT, player.fake.type(0, 10, 0));
    }

    @Test
    public void brushMaskDoesNotLeakIntoTheGlobalMask() throws Exception {
        player.run("/gmask stone,dirt #existing");
        player.fake.put(0, 10, 0, BlockID.STONE, 0);
        player.run("/br sphere dirt 1");
        player.run("/mask stone");
        brushClick();
        // The brush mask (stone only) must not stick to the next command
        player.fake.put(3, 10, 0, BlockID.DIRT, 0);
        player.select("3,10,0", "3,10,0");
        player.run("//set stone");
        assertEquals(BlockID.STONE, player.fake.type(3, 10, 0));
    }

    @Test
    public void wornToolsKeepTheirWearInChestsAndDrops() {
        short wear = 1000;
        ChestBlock chest = new ChestBlock(0);
        chest.setItems(new BaseItemStack[] { new BaseItemStack(278, 1, wear) });
        player.fake.put(0, 10, 0, BlockID.CHEST, 0);

        player.world.copyToWorld(new Vector(0, 10, 0), chest);
        player.world.dropItem(new Vector(0, 10, 0), new BaseItemStack(278, 1, wear));

        assertEquals(wear, player.fake.chest[0].getDurability());
        assertEquals(wear, player.fake.dropped.get(0).getDurability());
    }

    private void removeTreeOnSmallStack() throws Throwable {
        final Throwable[] failure = new Throwable[1];
        Thread thread = new Thread(null, new Runnable() {
            public void run() {
                try {
                    new FloatingTreeRemover().actPrimary(player.we.getServer(), player.config,
                            player, player.we.getSession(player),
                            new WorldVector(player.world, 0, 40, 0));
                } catch (Throwable t) {
                    failure[0] = t;
                }
            }
        }, "small-stack", 180 * 1024);
        thread.start();
        thread.join();
        if (failure[0] != null) {
            throw failure[0];
        }
    }

    @Test
    public void treeRemoverHandlesABigCanopy() throws Throwable {
        for (int x = -8; x <= 8; ++x) {
            for (int y = 32; y <= 48; ++y) {
                for (int z = -8; z <= 8; ++z) {
                    player.fake.put(x, y, z, BlockID.LEAVES, 0);
                }
            }
        }
        removeTreeOnSmallStack();
        assertEquals(BlockID.AIR, player.fake.type(8, 48, 8));
    }

    @Test
    public void treeRemoverLeavesStandingTrees() throws Throwable {
        player.fake.put(0, 38, 0, BlockID.DIRT, 0);
        player.fake.put(0, 39, 0, BlockID.LOG, 0);
        player.fake.put(0, 40, 0, BlockID.LOG, 0);
        removeTreeOnSmallStack();
        assertEquals(BlockID.LOG, player.fake.type(0, 40, 0));
        assertTrue(player.messages.contains("That's not a floating tree."));
    }

    @Test
    public void dataCyclerStaysInRangeBackwards() {
        int[][] blockAndCount = {
            { BlockID.LOG, 3 }, { BlockID.LEAVES, 3 }, { BlockID.SAPLING, 4 },
            { BlockID.CACTUS, 16 }, { BlockID.SOIL, 9 }, { BlockID.CROPS, 6 },
            { BlockID.WOODEN_STAIRS, 4 }, { BlockID.SIGN_POST, 16 }, { BlockID.STEP, 4 },
            { BlockID.DOUBLE_STEP, 4 }, { BlockID.PUMPKIN, 4 } };
        com.sk89q.worldedit.tools.BlockDataCyler cycler =
                new com.sk89q.worldedit.tools.BlockDataCyler();
        for (int[] block : blockAndCount) {
            player.fake.put(0, 10, 0, block[0], 0);
            cycler.actSecondary(player.we.getServer(), player.config, player,
                    player.we.getSession(player), new WorldVector(player.world, 0, 10, 0));
            assertEquals("block " + block[0], block[1] - 1, player.fake.data(0, 10, 0));
        }
        player.fake.put(0, 10, 0, BlockID.WALL_SIGN, 2);
        cycler.actSecondary(player.we.getServer(), player.config, player,
                player.we.getSession(player), new WorldVector(player.world, 0, 10, 0));
        assertEquals("wall sign", 5, player.fake.data(0, 10, 0));
    }
}
