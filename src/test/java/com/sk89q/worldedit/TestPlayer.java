package com.sk89q.worldedit;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.sk89q.worldedit.bags.BlockBag;
import com.sk89q.worldedit.bags.BlockBagException;
import com.sk89q.worldedit.bags.OutOfBlocksException;
import com.sk89q.worldedit.bukkit.BukkitWorld;

/** A player in a FakeWorld who can run real commands. */
class TestPlayer extends LocalPlayer {
    final FakeWorld fake = new FakeWorld();
    final LocalWorld world = new BukkitWorld(fake.world);
    final List<String> messages = new ArrayList<String>();
    /** What the player carries: block ID to amount. */
    final Map<Integer, Integer> inventory = new HashMap<Integer, Integer>();
    /** Permissions the player does not have. */
    final List<String> denied = new ArrayList<String>();
    int itemInHand = 280;
    WorldVector lookingAt;
    Vector position = new Vector(0, 10, 0);

    final LocalConfiguration config = new LocalConfiguration() {
        @Override
        public void load() {
        }
    };

    final WorldEdit we = new WorldEdit(SERVER, config);

    private static final ServerInterface SERVER = new ServerInterface() {
        @Override
        public int resolveItem(String name) {
            return 0;
        }

        @Override
        public boolean isValidMobType(String type) {
            return true;
        }

        @Override
        public void reload() {
        }
    };

    TestPlayer() {
        super(SERVER);
        config.showFirstUseVersion = false;
    }

    /** Runs a command line as typed in chat, for example "//set stone". */
    void run(String line) {
        messages.clear();
        we.handleCommand(this, line.split(" "));
    }

    void select(String from, String to) {
        run("//pos1 " + from);
        run("//pos2 " + to);
    }

    int carried(int id) {
        Integer amount = inventory.get(id);
        return amount == null ? 0 : amount;
    }

    @Override
    public BlockBag getInventoryBlockBag() {
        return new BlockBag() {
            private Map<Integer, Integer> items;

            private void change(int id, int by) {
                if (items == null) {
                    items = new HashMap<Integer, Integer>(inventory);
                }
                Integer amount = items.get(id);
                items.put(id, (amount == null ? 0 : amount) + by);
            }

            @Override
            public void fetchBlock(int id) throws BlockBagException {
                change(id, 0);
                if (items.get(id) < 1) {
                    throw new OutOfBlocksException();
                }
                change(id, -1);
            }

            @Override
            public void storeBlock(int id) {
                change(id, 1);
            }

            @Override
            public void flushChanges() {
                if (items != null) {
                    inventory.clear();
                    inventory.putAll(items);
                    items = null;
                }
            }

            @Override
            public void addSourcePosition(Vector pos) {
            }

            @Override
            public void addSingleSourcePosition(Vector pos) {
            }
        };
    }

    @Override
    public WorldVector getBlockTrace(int range, boolean useLastBlock) {
        return lookingAt;
    }

    @Override
    public boolean hasPermission(String perm) {
        return !denied.contains(perm);
    }

    @Override
    public void print(String msg) {
        messages.add(msg);
    }

    @Override
    public void printError(String msg) {
        messages.add(msg);
    }

    @Override
    public void printRaw(String msg) {
        messages.add(msg);
    }

    @Override
    public void printDebug(String msg) {
        messages.add(msg);
    }

    @Override
    public String getName() {
        return "tester";
    }

    @Override
    public LocalWorld getWorld() {
        return world;
    }

    @Override
    public WorldVector getPosition() {
        return new WorldVector(world, position.getX(), position.getY(), position.getZ());
    }

    @Override
    public int getItemInHand() {
        return itemInHand;
    }

    @Override
    public double getPitch() {
        return 0;
    }

    @Override
    public double getYaw() {
        return 0;
    }

    @Override
    public void giveItem(int type, int amt) {
    }

    @Override
    public void setPosition(Vector pos, float pitch, float yaw) {
        position = pos;
    }

    @Override
    public String[] getGroups() {
        return new String[0];
    }
}
