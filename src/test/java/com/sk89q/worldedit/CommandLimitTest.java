package com.sk89q.worldedit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import com.sk89q.worldedit.blocks.BlockID;

public class CommandLimitTest {
    private final TestPlayer player = new TestPlayer();

    @Test
    public void restrictedPlayerCannotRemoveTheBlockLimit() {
        player.denied.add("worldedit.limit.unrestricted");
        player.config.maxChangeLimit = 100;

        player.run("//limit -1");

        assertEquals(100, player.we.getSession(player).getBlockChangeLimit());
    }

    @Test
    public void unrestrictedPlayerMayRemoveTheBlockLimit() {
        player.config.maxChangeLimit = 100;
        player.run("//limit -1");
        assertEquals(-1, player.we.getSession(player).getBlockChangeLimit());
    }

    @Test
    public void everySizedCommandObeysMaxRadius() {
        player.config.maxRadius = 5;
        String[] commands = {
            "//hcyl stone 8", "//cyl stone 8", "//hsphere stone 8", "//sphere stone 8",
            "//sphere stone 2,8,2", "//hsphere -q stone 8", "//sphere -q stone 8",
            "//pyramid stone 8", "//hpyramid stone 8", "/forestgen 8", "/pumpkins 8",
            "/snow 8", "/thaw 8", "/green 8", "//replacenear 8 stone dirt" };
        for (String command : commands) {
            player.run(command);
            assertTrue(command + " said " + player.messages,
                    player.messages.contains("Maximum radius: 5"));
        }
    }

    @Test
    public void smoothingRepeatsAreCapped() {
        player.select("0,10,0", "1,10,1");
        player.run("//smooth 1000000");
        assertTrue(player.messages.toString(),
                player.messages.contains("Maximum smoothing iterations: 20"));
        player.run("/br smooth 2 1000000");
        assertTrue(player.messages.toString(),
                player.messages.contains("Maximum smoothing iterations: 20"));
    }

    @Test
    public void redoStopsWhenNothingIsLeft() {
        player.run("//redo 1000");
        assertEquals(1, player.messages.size());
    }

    @Test
    public void delchunksIsGone() {
        assertTrue(!player.we.getCommands().containsKey("delchunks"));
    }

    @Test
    public void extinguisherBrushTakesARadius() throws Exception {
        player.run("/br ex 3");
        assertEquals(3, player.we.getSession(player)
                .getBrushTool(player.itemInHand).getSize(), 0);
    }

    @Test
    public void ascendWithNowhereToGoSaysSo() {
        player.run("/ascend");
        assertEquals("No free spot above you found.", player.messages.get(0));
        player.run("/descend");
        assertEquals("No free spot below you found.", player.messages.get(0));
    }

    @Test
    public void ascendCountsOnlyRealMoves() {
        player.fake.put(0, 12, 0, BlockID.STONE, 0);
        player.position = new Vector(0, 1, 0);
        player.fake.put(0, 0, 0, BlockID.STONE, 0);
        player.run("/ascend 5");
        assertEquals("Ascended a level.", player.messages.get(0));
    }
}
