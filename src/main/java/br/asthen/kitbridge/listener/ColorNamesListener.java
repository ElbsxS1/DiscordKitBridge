package br.asthen.kitbridge.listener;

import br.asthen.kitbridge.DiscordKitBridge;
import br.asthen.kitbridge.core.ColorNames;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Lets Java players colour item names in the anvil by typing {@code &a}, {@code &l}, {@code &#ff8800} (or {@code §a}),
 * the same result Bedrock players get with {@code §}. Only the preview/result item is changed, nothing else.
 */
public final class ColorNamesListener implements Listener {

    public static final String PERMISSION = "discordkitbridge.colornames";

    private static final LegacyComponentSerializer SERIALIZER = LegacyComponentSerializer.builder()
            .character('&').hexCharacter('#').hexColors().build();

    private final DiscordKitBridge plugin;

    public ColorNamesListener(DiscordKitBridge plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPrepare(PrepareAnvilEvent e) {
        if (!plugin.getConfig().getBoolean("color-names.enabled", true)) return;
        ItemStack result = e.getResult();
        if (result == null || result.isEmpty() || !result.hasItemMeta()) return;
        if (!(e.getView().getPlayer() instanceof Player p) || !p.hasPermission(PERMISSION)) return;

        Component name = result.getItemMeta().displayName();
        if (name == null) return;
        String plain = PlainTextComponentSerializer.plainText().serialize(name);
        if (!ColorNames.hasCodes(plain)) return;

        boolean hex = plugin.getConfig().getBoolean("color-names.hex", true);
        boolean magic = plugin.getConfig().getBoolean("color-names.allow-magic", false);
        String normalized = ColorNames.normalize(plain, hex, magic);
        if (ColorNames.strip(normalized).isBlank()) return; // only codes typed: keep as typed, do not make an invisible name

        Component colored = SERIALIZER.deserialize(normalized);
        if (!plugin.getConfig().getBoolean("color-names.italic", false)) {
            colored = colored.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
        }
        ItemStack out = result.clone();
        ItemMeta meta = out.getItemMeta();
        meta.displayName(colored);
        out.setItemMeta(meta);
        e.setResult(out);
    }
}
