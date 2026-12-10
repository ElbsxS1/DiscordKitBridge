package br.asthen.kitbridge.bukkit;

import br.asthen.kitbridge.kit.KitData;
import br.asthen.kitbridge.kit.KitManager.KitException;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.block.ShulkerBox;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;

import java.util.ArrayList;
import java.util.List;

/**
 * Converts between Shulker Box items and {@link KitData}.
 * Items are stored with {@code ItemStack#serializeAsBytes()}: the native, versioned format the
 * server itself uses, so nothing on the item is lost or reinterpreted.
 */
public final class KitSerializer {

    private KitSerializer() {
    }

    /**
     * Builds a kit from every filled Shulker Box in the player's inventory (hotbar and main storage,
     * in slot order — the one in their hand counts too). A kit can be registered from more than one
     * Shulker Box: all of them are delivered together, later, as one kit. Empty Shulker Boxes are
     * ignored.
     */
    public static KitData fromInventory(Player holder, String name, String creator) throws KitException {
        List<KitData.BoxData> boxes = new ArrayList<>();
        for (ItemStack it : holder.getInventory().getStorageContents()) {
            if (it == null || it.isEmpty() || !Tag.ITEMS_SHULKER_BOXES.isTagged(it.getType())) continue;
            KitData.BoxData box = readShulker(it);
            if (box != null) boxes.add(box);
        }
        if (boxes.isEmpty()) {
            throw new KitException("Nenhuma Shulker Box com itens encontrada no seu inventário. "
                    + "Guarde (ou segure) uma ou mais Shulker Box cheias e tente de novo.");
        }
        return new KitData(name, System.currentTimeMillis(), creator, true, boxes, KitData.NO_PRICE);
    }

    /** @return the box's material and items, or null if it is empty (not part of the kit) */
    private static KitData.BoxData readShulker(ItemStack held) {
        if (!(held.getItemMeta() instanceof BlockStateMeta meta) || !meta.hasBlockState()
                || !(meta.getBlockState() instanceof ShulkerBox box)) {
            return null;
        }
        ItemStack[] contents = box.getSnapshotInventory().getContents();
        List<KitData.Slot> slots = new ArrayList<>();
        for (int i = 0; i < contents.length; i++) {
            ItemStack it = contents[i];
            if (it == null || it.isEmpty()) continue;
            slots.add(new KitData.Slot(i, it.serializeAsBytes()));
        }
        return slots.isEmpty() ? null : new KitData.BoxData(held.getType().name(), slots);
    }

    /** @throws KitException if any stored item can no longer be read (nothing is partially returned) */
    public static List<ItemStack> toItems(KitData kit) throws KitException {
        List<ItemStack> items = new ArrayList<>(kit.itemCount());
        for (KitData.BoxData box : kit.boxes()) {
            for (KitData.Slot s : box.slots()) {
                items.add(decode(s));
            }
        }
        return items;
    }

    /**
     * Builds the Shulker Box items a player receives: one per registered box, each holding its own
     * items in their original slots. All boxes are decoded up front, so a corrupt kit fails before
     * anything is handed to the caller.
     */
    public static List<ItemStack> toShulkers(KitData kit) throws KitException {
        List<ItemStack> out = new ArrayList<>(kit.boxCount());
        for (KitData.BoxData box : kit.boxes()) {
            out.add(toShulker(kit.name(), box));
        }
        return out;
    }

    private static ItemStack decode(KitData.Slot s) throws KitException {
        try {
            ItemStack it = ItemStack.deserializeBytes(s.data());
            if (it.isEmpty()) throw new KitException("Item vazio no slot " + s.slot());
            return it;
        } catch (KitException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new KitException("Item ilegível no slot " + s.slot() + ": " + e.getMessage());
        }
    }

    private static ItemStack toShulker(String kitName, KitData.BoxData boxData) throws KitException {
        Material type = boxData.material() == null ? null : Material.matchMaterial(boxData.material());
        if (type == null || !Tag.ITEMS_SHULKER_BOXES.isTagged(type)) type = Material.SHULKER_BOX;

        ItemStack box = new ItemStack(type);
        if (!(box.getItemMeta() instanceof BlockStateMeta meta) || !(meta.getBlockState() instanceof ShulkerBox state)) {
            throw new KitException("Não foi possível montar a Shulker Box do kit.");
        }
        Inventory inv = state.getSnapshotInventory();
        for (KitData.Slot s : boxData.slots()) {
            if (s.slot() < 0 || s.slot() >= 27) throw new KitException("Slot inválido no kit: " + s.slot());
            inv.setItem(s.slot(), decode(s));
        }
        meta.setBlockState(state);
        meta.itemName(Component.text(kitName));
        box.setItemMeta(meta);
        return box;
    }
}
