package br.asthen.kitbridge.kit;

import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * A stored kit. Every item is kept as the opaque byte blob produced by Paper's
 * {@code ItemStack#serializeAsBytes()}, which carries the item's data version, so
 * enchantments, names, lore, durability and all data components survive restarts and
 * server upgrades without this class knowing anything about them.
 *
 * <p>A kit is delivered as one or more Shulker Boxes ({@link #boxes}), given together or not at all.
 * This lets a kit be bigger than the 27 slots of a single Shulker Box: register it from two (or more)
 * full Shulker Boxes and the player receives all of them in one delivery.
 *
 * <p>{@code priceCents} is the sale price in cents (R$ 29,90 = 2990), or {@link #NO_PRICE}. Both the
 * price and each box's material are optional, so kits saved by older versions keep loading.
 */
public record KitData(String name, long createdAt, String createdBy, boolean enabled, List<BoxData> boxes,
                      long priceCents) {

    public static final int FORMAT = 2;
    public static final long NO_PRICE = -1L;
    private static final Pattern BOX = Pattern.compile("^[A-Z_]{1,40}$");

    public record Slot(int slot, byte[] data) {
    }

    /** One delivered Shulker Box: its material (e.g. "BLUE_SHULKER_BOX", or null for the default colour)
     *  and the items inside it, each at its original slot (0-26). */
    public record BoxData(String material, List<Slot> slots) {
        public BoxData {
            slots = List.copyOf(slots);
        }
    }

    public KitData {
        boxes = List.copyOf(boxes);
    }

    /** Kit with a single Shulker Box, a price and a box colour (what earlier versions always produced). */
    public KitData(String name, long createdAt, String createdBy, boolean enabled, List<Slot> slots,
                   long priceCents, String box) {
        this(name, createdAt, createdBy, enabled,
                slots.isEmpty() ? List.<BoxData>of() : List.of(new BoxData(box, slots)), priceCents);
    }

    /** Kit without a price and with the default box (or no box at all, e.g. the permanent backpack). */
    public KitData(String name, long createdAt, String createdBy, boolean enabled, List<Slot> slots) {
        this(name, createdAt, createdBy, enabled, slots, NO_PRICE, null);
    }

    public int itemCount() {
        int n = 0;
        for (BoxData b : boxes) n += b.slots().size();
        return n;
    }

    /** How many Shulker Boxes this kit is delivered as (0 for a kit with no items, like the backpack). */
    public int boxCount() {
        return boxes.size();
    }

    /** Items of the kit's first Shulker Box, or empty if it has none. Convenience for the common
     *  single-box kit; use {@link #boxes()} for a kit registered from more than one box. */
    public List<Slot> slots() {
        return boxes.isEmpty() ? List.of() : boxes.get(0).slots();
    }

    /** Material of the kit's first Shulker Box, or null (none, or the default colour). */
    public String box() {
        return boxes.isEmpty() ? null : boxes.get(0).material();
    }

    public boolean hasPrice() {
        return priceCents > 0;
    }

    public KitData withEnabled(boolean value) {
        return new KitData(name, createdAt, createdBy, value, boxes, priceCents);
    }

    public KitData withPrice(long cents) {
        return new KitData(name, createdAt, createdBy, enabled, boxes, cents);
    }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("format", FORMAT);
        m.put("name", name);
        m.put("created_at", createdAt);
        m.put("created_by", createdBy);
        m.put("enabled", enabled);
        if (hasPrice()) m.put("price_cents", priceCents);
        List<Object> boxArr = new ArrayList<>();
        for (BoxData b : boxes) {
            Map<String, Object> bm = new LinkedHashMap<>();
            if (b.material() != null) bm.put("box", b.material());
            List<Object> items = new ArrayList<>();
            for (Slot s : b.slots()) {
                Map<String, Object> im = new LinkedHashMap<>();
                im.put("slot", s.slot());
                im.put("data", Base64.getEncoder().encodeToString(s.data()));
                items.add(im);
            }
            bm.put("items", items);
            boxArr.add(bm);
        }
        m.put("boxes", boxArr);
        return m;
    }

    @SuppressWarnings("unchecked")
    public static KitData fromMap(Map<String, Object> m) {
        try {
            long format = ((Number) m.getOrDefault("format", 1L)).longValue();
            if (format != 1 && format != FORMAT) throw new IllegalArgumentException("Unsupported kit format " + format);
            String name = (String) m.get("name");
            if (name == null) throw new IllegalArgumentException("Missing name");
            long createdAt = ((Number) m.getOrDefault("created_at", 0L)).longValue();
            String createdBy = String.valueOf(m.getOrDefault("created_by", "unknown"));
            boolean enabled = !(m.get("enabled") instanceof Boolean b) || b;
            long price = m.get("price_cents") instanceof Number n && n.longValue() > 0 ? n.longValue() : NO_PRICE;

            List<BoxData> boxes = new ArrayList<>();
            if (format == 1) {
                // legacy single-box format: one flat "items" list plus an optional top-level "box"
                String box = m.get("box") instanceof String s && BOX.matcher(s).matches() ? s : null;
                List<Slot> slots = readSlots(m.get("items"));
                if (!slots.isEmpty()) boxes.add(new BoxData(box, slots));
            } else {
                Object rawBoxes = m.get("boxes");
                if (!(rawBoxes instanceof List<?> list)) throw new IllegalArgumentException("Missing boxes");
                for (Object o : list) {
                    Map<String, Object> bm = (Map<String, Object>) o;
                    String box = bm.get("box") instanceof String s && BOX.matcher(s).matches() ? s : null;
                    boxes.add(new BoxData(box, readSlots(bm.get("items"))));
                }
            }
            return new KitData(name, createdAt, createdBy, enabled, boxes, price);
        } catch (ClassCastException | NullPointerException e) {
            throw new IllegalArgumentException("Malformed kit file", e);
        }
    }

    @SuppressWarnings("unchecked")
    private static List<Slot> readSlots(Object raw) {
        List<Slot> slots = new ArrayList<>();
        if (!(raw instanceof List<?> list)) return slots;
        for (Object o : list) {
            Map<String, Object> im = (Map<String, Object>) o;
            int slot = ((Number) im.get("slot")).intValue();
            byte[] data = Base64.getDecoder().decode((String) im.get("data"));
            slots.add(new Slot(slot, data));
        }
        return slots;
    }
}
