package com.sk89q.worldedit;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import com.sk89q.worldedit.blocks.BlockID;

/**
 * In-memory Bukkit world that copies the Beta 1.7.3 server side effects of
 * placing a block: furnaces re-orient, equal slabs merge, lone bed halves break,
 * unpowered extended pistons retract.
 */
class FakeWorld implements InvocationHandler {
    /** Offset from a bed's foot to its head, indexed by data & 3 (BlockBed.a). */
    static final int[][] BED_HEAD = { {0, 1}, {-1, 0}, {0, -1}, {1, 0} };

    /** Bed items the server would have dropped. */
    int drops;

    /** Items dropped into the world. */
    final List<ItemStack> dropped = new ArrayList<ItemStack>();

    /** Contents of the only chest. */
    final ItemStack[] chest = new ItemStack[27];

    private final Map<String, int[]> blocks = new HashMap<String, int[]>();
    final World world = (World) proxy(World.class, this);

    private static Object proxy(Class<?> type, InvocationHandler handler) {
        return Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, handler);
    }

    int type(int x, int y, int z) {
        return cell(x, y, z)[0];
    }

    int data(int x, int y, int z) {
        return cell(x, y, z)[1];
    }

    /** Sets up a block directly, with no side effects. */
    void put(int x, int y, int z, int type, int data) {
        blocks.put(x + "," + y + "," + z, new int[] { type, data });
    }

    private int[] cell(int x, int y, int z) {
        int[] cell = blocks.get(x + "," + y + "," + z);
        return cell == null ? new int[2] : cell;
    }

    private boolean place(int x, int y, int z, int type, int data, boolean physics) {
        if (type(x, y, z) == type && data(x, y, z) == data) {
            return false;
        }
        put(x, y, z, type, data);
        onPlace(x, y, z, type, data);
        if (physics) {
            notifyNeighbours(x, y, z);
        }
        return true;
    }

    private void onPlace(int x, int y, int z, int type, int data) {
        if (type == BlockID.FURNACE || type == BlockID.BURNING_FURNACE) {
            put(x, y, z, type, 3);
        } else if (isPiston(type)) {
            pistonPhysics(x, y, z);
        } else if (type == BlockID.STEP && type(x, y - 1, z) == BlockID.STEP
                && data(x, y - 1, z) == data) {
            place(x, y, z, 0, 0, true);
            place(x, y - 1, z, BlockID.DOUBLE_STEP, data, true);
        }
    }

    private void notifyNeighbours(int x, int y, int z) {
        bedPhysics(x - 1, y, z);
        bedPhysics(x + 1, y, z);
        bedPhysics(x, y, z - 1);
        bedPhysics(x, y, z + 1);
        pistonPhysics(x - 1, y, z);
        pistonPhysics(x + 1, y, z);
        pistonPhysics(x, y, z - 1);
        pistonPhysics(x, y, z + 1);
    }

    private static boolean isPiston(int type) {
        return type == BlockID.PISTON_BASE || type == BlockID.PISTON_STICKY_BASE;
    }

    /** Nothing here is powered. A head passes the update on to its base. */
    private void pistonPhysics(int x, int y, int z) {
        if (type(x, y, z) == BlockID.PISTON_EXTENSION) {
            z += (data(x, y, z) & 7) == 2 ? 1 : -1;
        }
        int data = data(x, y, z);
        if (isPiston(type(x, y, z)) && (data & 8) != 0) {
            put(x, y, z, BlockID.PISTON_MOVING_PIECE, data & 7);
            put(x, y, z + ((data & 7) == 2 ? -1 : 1), 0, 0);
        }
    }

    private void bedPhysics(int x, int y, int z) {
        if (type(x, y, z) != BlockID.BED) {
            return;
        }
        int[] head = BED_HEAD[data(x, y, z) & 3];
        int sign = (data(x, y, z) & 8) != 0 ? -1 : 1;
        if (type(x + sign * head[0], y, z + sign * head[1]) != BlockID.BED) {
            if (sign == 1) {
                ++drops;
            }
            place(x, y, z, 0, 0, true);
        }
    }

    private Block block(final int x, final int y, final int z) {
        return (Block) proxy(Block.class, new InvocationHandler() {
            public Object invoke(Object self, Method method, Object[] args) {
                String name = method.getName();
                boolean physics = args == null || !Boolean.FALSE.equals(args[args.length - 1]);
                if (name.equals("getState") && type(x, y, z) == BlockID.CHEST) {
                    return chestState();
                } else if (name.equals("getTypeId")) {
                    return type(x, y, z);
                } else if (name.equals("getData")) {
                    return (byte) data(x, y, z);
                } else if (name.equals("setTypeId")) {
                    return place(x, y, z, (Integer) args[0], 0, physics);
                } else if (name.equals("setTypeIdAndData")) {
                    return place(x, y, z, (Integer) args[0], (Byte) args[1], physics);
                } else if (name.equals("setData")) {
                    put(x, y, z, type(x, y, z), (Byte) args[0]);
                    if (physics) {
                        notifyNeighbours(x, y, z);
                    }
                }
                return null;
            }
        });
    }

    private Object chestState() {
        final Object inventory = proxy(Inventory.class, new InvocationHandler() {
            public Object invoke(Object self, Method method, Object[] args) {
                String name = method.getName();
                if (name.equals("getSize")) {
                    return chest.length;
                } else if (name.equals("setItem")) {
                    chest[(Integer) args[0]] = (ItemStack) args[1];
                } else if (name.equals("clear")) {
                    java.util.Arrays.fill(chest, null);
                }
                return null;
            }
        });
        return proxy(Chest.class, new InvocationHandler() {
            public Object invoke(Object self, Method method, Object[] args) {
                return inventory;
            }
        });
    }

    public Object invoke(Object self, Method method, Object[] args) {
        String name = method.getName();
        if (name.equals("equals")) {
            return self == args[0];
        } else if (name.equals("hashCode")) {
            return System.identityHashCode(self);
        } else if (name.equals("getName")) {
            return "world";
        } else if (name.equals("dropItemNaturally")) {
            dropped.add((ItemStack) args[1]);
            return null;
        } else if (name.equals("regenerateChunk")) {
            for (int x = 0; x < 16; ++x) {
                for (int y = 0; y < 128; ++y) {
                    for (int z = 0; z < 16; ++z) {
                        blocks.remove((((Integer) args[0]) * 16 + x) + "," + y + ","
                                + (((Integer) args[1]) * 16 + z));
                    }
                }
            }
            return true;
        } else if (name.equals("getBlockAt")) {
            return block((Integer) args[0], (Integer) args[1], (Integer) args[2]);
        } else if (name.equals("getBlockTypeIdAt")) {
            return type((Integer) args[0], (Integer) args[1], (Integer) args[2]);
        } else if (name.equals("isChunkLoaded")) {
            return true;
        }
        throw new UnsupportedOperationException(name);
    }
}
