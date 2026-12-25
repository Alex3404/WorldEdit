WorldEdit
=========

WorldEdit is a voxel and block manipulation library for Minecraft. It is
primarily a library but bindings to Bukkit (included) and SPC (external)
are available.

Compiling
---------

This branch targets Minecraft Beta 1.7.3 on [Project Poseidon](https://github.com/retromcorg/Project-Poseidon).
You need JDK 8. With `JAVA_HOME` pointing at it, run:

    ./mvnw clean package

The wrapper downloads Maven and the dependencies for you. On the server, put
`truezip.jar` and `js.jar` in `plugins/WorldEdit/`.

Fixes
-------------------

| Area | Before | After |
|------|--------|-------|
| Slabs | Stacked slabs merged into double slabs when pasted, or looked merged on screen. | They stay separate. |
| Furnaces | Faced the wrong way after paste, rotate, undo and redo. | Can be rotated, and keep their direction. |
| Beds | Could not be rotated or flipped, and broke into items when pasted or removed. | Can be rotated and flipped, and stay whole. |
| Rotation | Negative angles moved blocks without turning them. | Blocks turn too. |
| `//regen` | A global mask or inventory mode could destroy blocks outside the selection. | Blocks outside the selection are kept. |
| `//limit` | `//limit -1` let restricted players remove the block limit. | Refused when a maximum is set. |
| `max-radius` | Cylinders, spheres, pyramids, forests, pumpkins, snow, thaw, green and `//replacenear` ignored it. | All of them obey it. |
| Smoothing | Any number of repeats. | At most 20. |
| `//redo` | A large count flooded chat and hung the server. | Stops when nothing is left. |
| Inventory mode | Undo, redo, flood fill, tree remover, pickaxes and scripts lost or duplicated items. | The inventory is updated correctly. |
| Brushes | Failed when a global mask was set, and could change that mask. | Work with a global mask and leave it alone. |
| Item wear | Worn tools in chests were corrupted by paste, undo, regen and restore. | Wear is kept. Items damaged earlier stay damaged. |
| File names | Schematic and snapshot names could reach outside their folders. | They cannot. |
| Session cleanup | Ran on a second thread while the server changed the same data. | Runs on the main thread. |
| Zip snapshots | Left files open. | Closes them. |
| `//save` | A failed save destroyed the old schematic. | The old file is kept. |
| Tree remover | Could crash on a large forest. | Handles it. |
| `/br ex` | Ignored the radius. | Uses it. |
| Data cycler | Cycling backwards could write invalid values. | Values stay in range. |
| `/ascend`, `/descend` | Reported levels you had not moved, and `/descend` said "above". | Report what happened. |

### Removed

* `/delchunks` and the `shell-save-type` setting. The script it wrote listed
  chunk files that Beta 1.7.3 does not use.
* The `#` file name (file picker window), the documentation printer and the
  built-in script fallback, none of which worked or were used.

### Good to know

* `max-radius` is `-1` (no limit) by default. Set it to get the protection above.
* In inventory mode, removed blocks come back as if mined: stone returns as
  cobblestone.
* With `many-drop-items` on, the area and recursive pickaxes drop items instead
  of adding them to your inventory.

Issue Tracker
-------------

Please submit bug reports and feature requests here:
http://redmine.sk89q.com/projects/worldedit/issues

Contributing
------------

We happily accept contributions. The best way to do this is to fork
WorldEdit on GitHub, add your changes, and then submit a pull request. We'll
look at it, make comments, and merge it into WorldEdit if everything
works out.

Your submissions have to be licensed under the GNU General Public License v3.