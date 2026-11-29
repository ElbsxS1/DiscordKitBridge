package br.asthen.kitbridge;

import br.asthen.kitbridge.core.ColorNames;

import static br.asthen.kitbridge.TestMain.*;

/** Tests added for 1.5.0 (cores nos nomes de item na bigorna). Pure logic only; the anvil event is in TESTING.md. */
final class Tests150 {

    private Tests150() {
    }

    static void runAll() throws Exception {
        section("1.5.0 — Cores na bigorna");

        test("hasCodes reconhece & e § com cor, formato, reset e hex", () -> {
            ok(ColorNames.hasCodes("&aVerde"), "&a");
            ok(ColorNames.hasCodes("§aVerde"), "§a");
            ok(ColorNames.hasCodes("&LNegrito"), "maiúscula");
            ok(ColorNames.hasCodes("&#ff8800Laranja"), "hex");
            ok(ColorNames.hasCodes("x&r"), "reset");
        });
        test("hasCodes ignora texto comum", () -> {
            ok(!ColorNames.hasCodes("Pão & Cia"), "& com espaço");
            ok(!ColorNames.hasCodes("Espada"), "sem código");
            ok(!ColorNames.hasCodes("&z"), "código inválido");
            ok(!ColorNames.hasCodes("&#ff88"), "hex curto");
            ok(!ColorNames.hasCodes(null), "null");
        });
        test("normalize troca § por & e põe em minúsculas", () -> {
            eq(ColorNames.normalize("§AOlá §L!", true, false), "&aOlá &l!", "§ e maiúsculas");
        });
        test("normalize respeita hex e magic", () -> {
            eq(ColorNames.normalize("&#FF8800X", true, false), "&#ff8800X", "hex ligado");
            eq(ColorNames.normalize("&#FF8800X", false, false), "X", "hex desligado");
            eq(ColorNames.normalize("&kX", true, false), "X", "magic desligado");
            eq(ColorNames.normalize("&kX", true, true), "&kX", "magic ligado");
        });
        test("normalize não mexe no que não é código", () -> {
            eq(ColorNames.normalize("Pão & Cia $1 \\d", true, false), "Pão & Cia $1 \\d", "texto comum e $ \\");
        });
        test("strip remove códigos", () -> {
            eq(ColorNames.strip("&a&lOi §c!"), "Oi !", "strip");
            ok(ColorNames.strip("&a&l").isBlank(), "só códigos");
        });
    }
}
