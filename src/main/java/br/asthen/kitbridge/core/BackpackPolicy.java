package br.asthen.kitbridge.core;

/** Which kit is the permanent backpack. It carries no items: buying it grants the backpack in AsthenEssentials. */
public final class BackpackPolicy {
    public static final String DEFAULT_NAME = "Mochila";

    private BackpackPolicy() {
    }

    public static boolean isBackpack(String kitName, String backpackName) {
        if (kitName == null) return false;
        String s = (backpackName == null || backpackName.isBlank()) ? DEFAULT_NAME : backpackName.strip();
        return kitName.strip().equalsIgnoreCase(s);
    }
}
