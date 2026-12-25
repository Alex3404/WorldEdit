// $Id$
/*
 * WorldEdit
 * Copyright (C) 2010 sk89q <http://www.sk89q.com>
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
*/

package com.sk89q.worldedit.tools;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import com.sk89q.worldedit.*;
import com.sk89q.worldedit.blocks.BaseBlock;
import com.sk89q.worldedit.blocks.BlockID;

/**
 * A pickaxe mode that removes floating treetops (logs and leaves not connected
 * to anything else)
 * 
 * @author Moo0
 */
public class FloatingTreeRemover implements BlockTool {
    private static final Vector[] SIDES = {
        new Vector(1, 0, 0), new Vector(-1, 0, 0), new Vector(0, 1, 0),
        new Vector(0, -1, 0), new Vector(0, 0, 1), new Vector(0, 0, -1) };

    private static final BaseBlock air = new BaseBlock(0);
    private int range;
    
    public FloatingTreeRemover() {
        this.range = 100;
    }
    
    public boolean canUse(LocalPlayer player) {
        return player.hasPermission("worldedit.tool.deltree");
    }
    
    public boolean actPrimary(ServerInterface server, LocalConfiguration config,
            LocalPlayer player, LocalSession session, WorldVector clicked) {
        LocalWorld world = clicked.getWorld();
        
        int initialType = world.getBlockType(clicked);
        int block;

        EditSession editSession = session.createEditSession(player);

        if (initialType != BlockID.LEAVES && initialType != BlockID.LOG) {
            player.printError("That's not a floating tree.");
            return true;
        }
        
        HashSet<BlockVector> blockSet = new HashSet<BlockVector>();
        try {
            if (!findFloatingTree(editSession, clicked.toBlockVector(), blockSet)) {
                player.printError("That's not a floating tree.");
                return true;
            }
            for (Iterator<BlockVector> iterator = blockSet.iterator(); iterator.hasNext();) {
                BlockVector blockVector = iterator.next();
                block = editSession.getBlock(blockVector).getType();
                if (block == BlockID.LEAVES || block == BlockID.LOG) {
                    editSession.setBlock(blockVector, air);
                }
            }
        } catch (MaxChangedBlocksException e) {
            player.printError("Max blocks change limit reached.");
        } finally {
            session.remember(editSession);
        }

        return true;
    }

    /**
     * Collects the leaves and logs joined to the start, within range.
     *
     * @return false if one of the logs stands on or against another block
     */
    private boolean findFloatingTree(EditSession editSession, BlockVector start,
            Set<BlockVector> tree) {
        // A queue, because recursing once per block overflows the stack
        Deque<BlockVector> queue = new ArrayDeque<BlockVector>();
        tree.add(start);
        queue.add(start);

        while (!queue.isEmpty()) {
            BlockVector pos = queue.remove();
            boolean isLog = editSession.getBlock(pos).getType() == BlockID.LOG;

            for (Vector side : SIDES) {
                BlockVector next = pos.add(side).toBlockVector();
                if (start.distance(next) > range || tree.contains(next)) {
                    continue;
                }

                int block = editSession.getBlock(next).getType();
                if (block == BlockID.LEAVES || block == BlockID.LOG) {
                    tree.add(next);
                    queue.add(next);
                } else if (block != BlockID.AIR && block != BlockID.SNOW && isLog) {
                    return false;
                }
            }
        }

        return true;
    }
}
