package com.sk89q.worldedit;

import static org.junit.Assert.assertEquals;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;
import com.sk89q.worldedit.blocks.BlockID;
import com.sk89q.worldedit.bukkit.BukkitWorld;

/** The client merges stacked slabs on screen, so their chunk must be sent again. */
public class SlabResendTest {
    private final Set<String> resent = new HashSet<String>();
    private final FakeWorld fake = new FakeWorld();
    private final LocalWorld world = new BukkitWorld(fake.world) {
        @Override
        protected void resendChunk(int x, int z) {
            resent.add(x + "," + z);
        }
    };

    /** Pastes a column of equal slabs at x=5, from y=10 up. */
    private void pasteSlabs(int height) throws Exception {
        for (int y = 0; y < height; ++y) {
            fake.put(0, 10 + y, 0, BlockID.STEP, 0);
        }
        CuboidClipboard clipboard = new CuboidClipboard(
                new Vector(1, height, 1), new Vector(0, 10, 0));
        clipboard.copy(new EditSession(world, -1));
        EditSession session = new EditSession(world, -1);
        session.enableQueue();
        clipboard.paste(session, new Vector(5, 10, 0), false);
        session.flushQueue();
        for (int y = 0; y < height; ++y) {
            assertEquals(BlockID.STEP, fake.type(5, 10 + y, 0));
        }
    }

    @Test
    public void freshStackIsSentTopDownWithoutResend() throws Exception {
        pasteSlabs(3);
        assertEquals(0, resent.size());
    }

    @Test
    public void slabPutOnExistingSlabResendsItsChunk() throws Exception {
        fake.put(5, 9, 0, BlockID.STEP, 0);
        pasteSlabs(1);
        assertEquals(Collections.singleton("0,0"), resent);
    }
}
