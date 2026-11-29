package br.asthen.kitbridge.core;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure logic for coloured item names typed in the anvil (no Bukkit, so it is unit-tested).
 *
 * <p>Java clients cannot type the section sign, so the player writes {@code &a}, {@code &l}, {@code &#ff8800}
 * (or {@code §a}, pasted/typed by Bedrock-style habit). {@link #normalize} turns all of them into the one form the
 * Paper layer feeds to its legacy serializer: {@code &} + code, hex as {@code &#rrggbb}.
 */
public final class ColorNames {

    private ColorNames() {
    }

    /** &x / §x with x a colour (0-9 a-f), format (k-o) or reset (r), or &#rrggbb / §#rrggbb. */
    private static final Pattern CODE = Pattern.compile("[&§](#[0-9a-fA-F]{6}|[0-9a-fk-orA-FK-OR])");

    /** True if the text contains at least one colour/format code. */
    public static boolean hasCodes(String text) {
        return text != null && CODE.matcher(text).find();
    }

    /**
     * Normalises codes: {@code §} becomes {@code &}, letters are lower-cased, hex is dropped when {@code hex} is false,
     * and obfuscated ({@code k}) is dropped unless {@code allowMagic}. Text that is not a code is left untouched
     * (so "Pão & Cia" stays as it is).
     */
    public static String normalize(String text, boolean hex, boolean allowMagic) {
        if (text == null) return "";
        Matcher m = CODE.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String code = m.group(1).toLowerCase();
            boolean isHex = code.startsWith("#");
            String rep;
            if (isHex) rep = hex ? "&" + code : "";
            else if (code.equals("k") && !allowMagic) rep = "";
            else rep = "&" + code;
            m.appendReplacement(sb, Matcher.quoteReplacement(rep));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /** The name as the player sees it, without any code (to check it is not empty after stripping). */
    public static String strip(String text) {
        return text == null ? "" : CODE.matcher(text).replaceAll("");
    }
}
