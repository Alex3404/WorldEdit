package com.sk89q.worldedit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import com.sk89q.worldedit.blocks.BaseBlock;
import com.sk89q.worldedit.blocks.BlockID;
import com.sk89q.worldedit.blocks.SignBlock;
import com.sk89q.worldedit.snapshots.InvalidSnapshotException;
import com.sk89q.worldedit.snapshots.Snapshot;
import com.sk89q.worldedit.snapshots.SnapshotRepository;

public class FileSafetyTest {
    @Rule
    public final TemporaryFolder temp = new TemporaryFolder();

    private final TestPlayer player = new TestPlayer();

    @Test
    public void schematicNamesCannotReachASiblingFolder() throws Exception {
        File dir = temp.newFolder("schematics");
        temp.newFolder("schematics-old");
        player.we.getSafeOpenFile(player, dir, "sub/ok", "schematic", null);
        try {
            player.we.getSafeOpenFile(player, dir, "../schematics-old/x.schematic", "schematic", null);
            fail("left the folder");
        } catch (FilenameException expected) {
        }
    }

    @Test
    public void snapshotNamesCannotLeaveTheRepository() throws Exception {
        File dir = temp.newFolder("backups");
        File outside = temp.newFolder("outside");
        new File(outside, "level.dat").createNewFile();
        File inside = new File(dir, "today");
        inside.mkdir();
        new File(inside, "level.dat").createNewFile();
        SnapshotRepository repo = new SnapshotRepository(dir);

        repo.getSnapshot("today");
        try {
            repo.getSnapshot("../outside");
            fail("left the repository");
        } catch (InvalidSnapshotException expected) {
        }
    }

    @Test
    public void checkingAZipBackupClosesIt() throws Exception {
        File fds = new File("/proc/self/fd");
        Assume.assumeTrue(fds.exists());
        File dir = temp.newFolder("backups");
        SnapshotRepository repo = new SnapshotRepository(dir);
        Snapshot[] snapshots = new Snapshot[100];
        for (int i = 0; i < snapshots.length; ++i) {
            ZipOutputStream zip = new ZipOutputStream(
                    new FileOutputStream(new File(dir, i + ".zip")));
            zip.putNextEntry(new ZipEntry("world"));
            zip.close();
            snapshots[i] = new Snapshot(repo, i + ".zip");
        }

        int before = fds.list().length;
        for (Snapshot snapshot : snapshots) {
            assertTrue(snapshot.containsWorld("world"));
        }
        assertTrue("files left open: " + (fds.list().length - before),
                fds.list().length - before < 20);
    }

    @Test
    public void failedSaveKeepsTheOldSchematic() throws Exception {
        File file = temp.newFile("house.schematic");
        FileOutputStream out = new FileOutputStream(file);
        out.write(42);
        out.close();
        // A sign without text makes the writer fail half way
        CuboidClipboard clipboard = new CuboidClipboard(new Vector(1, 1, 1), new Vector());
        clipboard.copy(new EditSession(player.world, -1));
        clipboard.getPoint(new Vector());
        player.fake.put(0, 10, 0, BlockID.STONE, 0);
        BaseBlock broken = new SignBlock(BlockID.SIGN_POST, 0, new String[4]);
        java.lang.reflect.Field data = CuboidClipboard.class.getDeclaredField("data");
        data.setAccessible(true);
        ((BaseBlock[][][]) data.get(clipboard))[0][0][0] = broken;

        try {
            clipboard.saveSchematic(file);
            fail("expected the write to fail");
        } catch (RuntimeException expected) {
        }

        assertEquals(1, file.length());
        FileInputStream in = new FileInputStream(file);
        assertEquals(42, in.read());
        in.close();
        assertEquals("no leftovers", 1, temp.getRoot().list().length);
    }

    @Test
    public void saveReplacesAnExistingSchematic() throws Exception {
        File file = temp.newFile("house.schematic");
        CuboidClipboard clipboard = new CuboidClipboard(new Vector(1, 1, 1), new Vector());
        clipboard.copy(new EditSession(player.world, -1));

        clipboard.saveSchematic(file);

        assertEquals(1, CuboidClipboard.loadSchematic(file).getSize().getBlockX());
    }
}
