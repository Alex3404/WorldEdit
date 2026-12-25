package com.sk89q.worldedit;

import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.Test;

/** Colliding hashes made large edits spend most of their time in map lookups. */
public class BlockVectorHashTest {
    @Test
    public void blocksOfALargeEditHaveDistinctHashes() {
        Set<Integer> hashes = new HashSet<Integer>();
        for (int x = -50; x < 50; ++x) {
            for (int y = 0; y < 128; ++y) {
                for (int z = -50; z < 50; ++z) {
                    hashes.add(new BlockVector(x, y, z).hashCode());
                }
            }
        }
        assertTrue("distinct: " + hashes.size(), hashes.size() > 1270000);
    }

    @Test
    public void chunksOfALargeRegionHaveDistinctHashes() {
        Set<Integer> hashes = new HashSet<Integer>();
        for (int x = -100; x < 100; ++x) {
            for (int z = -100; z < 100; ++z) {
                hashes.add(new BlockVector2D(x, z).hashCode());
            }
        }
        assertTrue("distinct: " + hashes.size(), hashes.size() > 39600);
    }
}
