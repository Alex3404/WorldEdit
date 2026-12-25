package com.sk89q.worldedit;

import static org.junit.Assert.assertEquals;

import org.junit.Test;
import com.sk89q.worldedit.CuboidClipboard.FlipDirection;
import com.sk89q.worldedit.blocks.BlockID;
import com.sk89q.worldedit.bukkit.BukkitWorld;
import com.sk89q.worldedit.data.BlockData;

public class ClipboardPlacementTest {
    private static final int Y = 10;

    private final FakeWorld fake = new FakeWorld();
    private final LocalWorld world = new BukkitWorld(fake.world);

    private EditSession session() {
        EditSession session = new EditSession(world, -1);
        session.enableQueue();
        return session;
    }

    private CuboidClipboard copy(int width, int height, int length) {
        CuboidClipboard clipboard = new CuboidClipboard(
                new Vector(width, height, length), new Vector(0, Y, 0));
        clipboard.copy(session());
        return clipboard;
    }

    private EditSession paste(CuboidClipboard clipboard, Vector pos) throws Exception {
        EditSession session = session();
        clipboard.paste(session, pos, false);
        session.flushQueue();
        return session;
    }

    private void assertBlock(int x, int y, int z, int type, int data) {
        String at = "at " + x + "," + y + "," + z;
        assertEquals("type " + at, type, fake.type(x, y, z));
        assertEquals("data " + at, data, fake.data(x, y, z));
    }

    @Test
    public void furnaceKeepsFacingOnPasteUndoAndRedo() throws Exception {
        for (int facing = 2; facing <= 5; ++facing) {
            fake.put(0, Y, 0, BlockID.FURNACE, facing);
            fake.put(1, Y, 0, BlockID.BURNING_FURNACE, facing);
            EditSession pasted = paste(copy(2, 1, 1), new Vector(5, Y, 5));
            assertBlock(5, Y, 5, BlockID.FURNACE, facing);
            assertBlock(6, Y, 5, BlockID.BURNING_FURNACE, facing);

            pasted.undo(session());
            assertBlock(5, Y, 5, BlockID.AIR, 0);
            pasted.redo(session());
            assertBlock(5, Y, 5, BlockID.FURNACE, facing);
            pasted.undo(session());
        }
    }

    @Test
    public void undoRestoresRemovedFurnaceFacing() throws Exception {
        fake.put(0, Y, 0, BlockID.FURNACE, 4);
        EditSession removed = session();
        removed.setBlock(new Vector(0, Y, 0), new com.sk89q.worldedit.blocks.BaseBlock(0));
        removed.flushQueue();

        removed.undo(session());
        assertBlock(0, Y, 0, BlockID.FURNACE, 4);
    }

    @Test
    public void stackedSlabsStaySeparate() throws Exception {
        for (int y = 0; y < 3; ++y) {
            fake.put(0, Y + y, 0, BlockID.STEP, 2);
        }
        EditSession pasted = paste(copy(1, 3, 1), new Vector(5, Y, 5));
        for (int y = 0; y < 3; ++y) {
            assertBlock(5, Y + y, 5, BlockID.STEP, 2);
        }

        pasted.undo(session());
        assertBlock(5, Y, 5, BlockID.AIR, 0);
        pasted.redo(session());
        assertBlock(5, Y + 1, 5, BlockID.STEP, 2);
    }

    @Test
    public void slabPastedOnExistingSlabStaysSeparate() throws Exception {
        fake.put(0, Y, 0, BlockID.STEP, 0);
        fake.put(5, Y - 1, 5, BlockID.STEP, 0);
        paste(copy(1, 1, 1), new Vector(5, Y, 5));
        assertBlock(5, Y - 1, 5, BlockID.STEP, 0);
        assertBlock(5, Y, 5, BlockID.STEP, 0);
    }

    /** Two beds side by side, both with the foot at z=0 and the head at z=1. */
    private void putBeds() {
        for (int x = 0; x < 2; ++x) {
            fake.put(x, Y, 0, BlockID.BED, 0);
            fake.put(x, Y, 1, BlockID.BED, 8);
        }
    }

    /** Counts whole beds (foot with a matching head) in a 16x16 area. */
    private int wholeBeds() {
        int beds = 0;
        for (int x = 10; x < 26; ++x) {
            for (int z = 10; z < 26; ++z) {
                int data = fake.data(x, Y, z);
                if (fake.type(x, Y, z) != BlockID.BED || (data & 8) != 0) {
                    continue;
                }
                int[] head = FakeWorld.BED_HEAD[data & 3];
                assertBlock(x + head[0], Y, z + head[1], BlockID.BED, data | 8);
                ++beds;
            }
        }
        return beds;
    }

    private void assertBedsSurvive(CuboidClipboard clipboard) throws Exception {
        EditSession pasted = paste(clipboard, new Vector(18, Y, 18));
        assertEquals(2, wholeBeds());
        pasted.undo(session());
        assertEquals(0, wholeBeds());
        assertEquals("dropped beds", 0, fake.drops);
        pasted.redo(session());
        assertEquals(2, wholeBeds());
    }

    @Test
    public void bedsSurvivePaste() throws Exception {
        putBeds();
        assertBedsSurvive(copy(2, 1, 2));
    }

    @Test
    public void bedsSurviveEveryRotation() throws Exception {
        putBeds();
        for (int angle : new int[] { 90, 180, 270, -90, -180, -270 }) {
            CuboidClipboard clipboard = copy(2, 1, 2);
            clipboard.rotate2D(angle);
            EditSession pasted = paste(clipboard, new Vector(18, Y, 18));
            assertEquals("angle " + angle, 2, wholeBeds());
            pasted.undo(session());
        }
    }

    @Test
    public void bedsSurviveEveryFlip() throws Exception {
        putBeds();
        for (FlipDirection dir : FlipDirection.values()) {
            CuboidClipboard clipboard = copy(2, 1, 2);
            clipboard.flip(dir);
            EditSession pasted = paste(clipboard, new Vector(18, Y, 18));
            assertEquals(dir.name(), 2, wholeBeds());
            pasted.undo(session());
        }
    }

    @Test
    public void undoBringsBackCutBeds() throws Exception {
        for (int x = 10; x < 12; ++x) {
            fake.put(x, Y, 10, BlockID.BED, 0);
            fake.put(x, Y, 11, BlockID.BED, 8);
        }
        EditSession cut = session();
        for (int x = 10; x < 12; ++x) {
            for (int z = 10; z < 12; ++z) {
                cut.setBlock(new Vector(x, Y, z), new com.sk89q.worldedit.blocks.BaseBlock(0));
            }
        }
        cut.flushQueue();
        assertEquals(0, wholeBeds());

        assertEquals("dropped beds", 0, fake.drops);

        cut.undo(session());
        assertEquals(2, wholeBeds());
    }

    @Test
    public void redoIgnoresLaterClipboardChanges() throws Exception {
        fake.put(0, Y, 0, BlockID.FURNACE, 2);
        CuboidClipboard clipboard = copy(1, 1, 1);
        EditSession pasted = paste(clipboard, new Vector(5, Y, 5));

        clipboard.rotate2D(90);
        clipboard.flip(FlipDirection.WEST_EAST);
        clipboard.rotate2D(90);
        pasted.undo(session());
        pasted.redo(session());
        assertBlock(5, Y, 5, BlockID.FURNACE, 2);
    }

    /** Extended pistons facing north and south, with a block beside each head. */
    @Test
    public void unpoweredExtendedPistonsStayExtended() throws Exception {
        for (int type : new int[] { BlockID.PISTON_BASE, BlockID.PISTON_STICKY_BASE }) {
            fake.put(0, Y, 0, BlockID.PISTON_EXTENSION, 2);
            fake.put(0, Y, 1, type, 10);
            fake.put(1, Y, 0, 1, 0);
            fake.put(0, Y, 2, type, 11);
            fake.put(0, Y, 3, BlockID.PISTON_EXTENSION, 3);
            EditSession pasted = paste(copy(2, 1, 4), new Vector(5, Y, 5));
            assertBlock(5, Y, 5, BlockID.PISTON_EXTENSION, 2);
            assertBlock(5, Y, 6, type, 10);
            assertBlock(5, Y, 7, type, 11);
            assertBlock(5, Y, 8, BlockID.PISTON_EXTENSION, 3);
            pasted.undo(session());
        }
    }

    /** Bit 8 (extended or powered) stays put while the facing turns. */
    @Test
    public void rotationKeepsTheFlagBit() {
        int[] pistons = { BlockID.PISTON_BASE, BlockID.PISTON_STICKY_BASE, BlockID.PISTON_EXTENSION };
        int[][] turns = { {0, 0}, {1, 1}, {2, 5}, {5, 3}, {3, 4}, {4, 2} };
        int[][] railTurns = { {0, 1}, {1, 0}, {2, 5}, {5, 3}, {3, 4}, {4, 2} };
        for (int flag : new int[] { 0, 8 }) {
            for (int type : pistons) {
                for (int[] turn : turns) {
                    assertEquals(turn[1] | flag, BlockData.rotate90(type, turn[0] | flag));
                    assertEquals(turn[0] | flag, BlockData.rotate90Reverse(type, turn[1] | flag));
                }
            }
            for (int type : new int[] { BlockID.POWERED_RAIL, BlockID.DETECTOR_RAIL }) {
                for (int[] turn : railTurns) {
                    assertEquals(turn[1] | flag, BlockData.rotate90(type, turn[0] | flag));
                    assertEquals(turn[0] | flag, BlockData.rotate90Reverse(type, turn[1] | flag));
                }
            }
        }
    }

    @Test
    public void negativeRotationTurnsBlockData() throws Exception {
        fake.put(0, Y, 0, BlockID.FURNACE, 2);
        CuboidClipboard clipboard = copy(1, 1, 1);
        clipboard.rotate2D(-90);
        assertEquals(4, clipboard.getPoint(new Vector()).getData());
    }
}
