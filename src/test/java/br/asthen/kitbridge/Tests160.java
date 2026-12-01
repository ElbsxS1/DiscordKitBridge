package br.asthen.kitbridge;

import br.asthen.kitbridge.core.BackpackPolicy;
import br.asthen.kitbridge.core.DeliveryOptions;
import br.asthen.kitbridge.core.Platform;
import br.asthen.kitbridge.core.RequestRecord;
import br.asthen.kitbridge.core.Status;
import br.asthen.kitbridge.kit.KitData;

import java.util.List;

import static br.asthen.kitbridge.TestMain.*;

/** Tests for the permanent backpack sold as a kit (grant instead of items, one per account). */
final class Tests160 {

    private Tests160() {
    }

    private static KitData backpackKit(String name) {
        return new KitData(name, 1L, "admin", true, List.of(), 3000L, null);
    }

    static void runAll() throws Exception {
        section("1.6.0 - Mochila permanente");

        test("BackpackPolicy ignora maiusculas e usa o nome padrao", () -> {
            ok(BackpackPolicy.isBackpack("mochila", "Mochila"), "case");
            ok(BackpackPolicy.isBackpack("Mochila", null), "default");
            ok(!BackpackPolicy.isBackpack("Kit_Dima", "Mochila"), "outro kit");
            ok(!BackpackPolicy.isBackpack(null, "Mochila"), "null");
        });

        test("compra aprovada: concede a mochila, nenhum item e entregue", () -> {
            try (Env e = new Env()) {
                e.kits.create(backpackKit("Mochila"));
                PlayerRefHolder.join(e, "Steve");
                RequestRecord r = run(e, req("b-1", "Steve", Platform.JAVA, "Mochila"));
                eq(Status.KIT_DELIVERED, r.status(), "status");
                eq(1, e.game.backpackOwners.size(), "concedida");
                ok(e.game.given.isEmpty(), "nenhum item/shulker entregue");
                eq(0, e.pending.keys().size(), "nada pendente");
            }
        });

        test("segunda compra da mesma conta: ALREADY_OWNED (bot deve revogar) e nada muda", () -> {
            try (Env e = new Env()) {
                e.kits.create(backpackKit("Mochila"));
                PlayerRefHolder.join(e, "Steve");
                eq(Status.KIT_DELIVERED, run(e, req("b-2", "Steve", Platform.JAVA, "Mochila")).status(), "primeira");
                RequestRecord r = run(e, req("b-3", "Steve", Platform.JAVA, "Mochila"));
                eq(Status.ALREADY_OWNED, r.status(), "segunda");
                eq(false, r.toMap().get("success"), "success=false");
                eq(409, r.status().http(), "http 409");
                eq(1, e.game.backpackOwners.size(), "continua uma so");
            }
        });

        test("contas diferentes recebem cada uma a sua", () -> {
            try (Env e = new Env()) {
                e.kits.create(backpackKit("Mochila"));
                PlayerRefHolder.join(e, "Steve");
                PlayerRefHolder.join(e, "Alex");
                eq(Status.KIT_DELIVERED, run(e, req("b-4", "Steve", Platform.JAVA, "Mochila")).status(), "Steve");
                eq(Status.KIT_DELIVERED, run(e, req("b-5", "Alex", Platform.JAVA, "Mochila")).status(), "Alex");
                eq(2, e.game.backpackOwners.size(), "duas");
            }
        });

        test("jogador offline: PLAYER_OFFLINE mesmo com require-online=false (nunca vira pendencia)", () -> {
            try (Env e = new Env()) {
                e.opts = new DeliveryOptions(true, false, true, true, 5, ".");
                e.kits.create(backpackKit("Mochila"));
                eq(Status.PLAYER_OFFLINE, run(e, req("b-6", "Fantasma", Platform.JAVA, "Mochila")).status(), "status");
                eq(0, e.pending.keys().size(), "nada pendente");
                eq(0, e.game.backpackOwners.size(), "nada concedido");
            }
        });

        test("AsthenEssentials ausente: BACKPACK_UNAVAILABLE e nada concedido", () -> {
            try (Env e = new Env()) {
                e.game.backpackMissing = true;
                e.kits.create(backpackKit("Mochila"));
                PlayerRefHolder.join(e, "Steve");
                eq(Status.BACKPACK_UNAVAILABLE, run(e, req("b-7", "Steve", Platform.JAVA, "Mochila")).status(), "status");
            }
        });

        test("kit desativado ou sem preco segue as regras normais; a mochila aparece na lista do bot com preco", () -> {
            try (Env e = new Env()) {
                e.kits.create(backpackKit("Mochila"));
                PlayerRefHolder.join(e, "Steve");
                eq(List.of("Mochila"), e.service.kits().stream().map(KitData::name).toList(), "listada");
                eq(3000L, e.service.kits().get(0).priceCents(), "preco");
                e.kits.setEnabled("Mochila", false);
                eq(Status.KIT_DISABLED, run(e, req("b-8", "Steve", Platform.JAVA, "Mochila")).status(), "desativada");
                eq(0, e.game.backpackOwners.size(), "nada concedido");
            }
        });

        test("nome configuravel: outro nome vira a mochila, o nome antigo vira kit comum", () -> {
            try (Env e = new Env()) {
                e.opts = new DeliveryOptions(true, true, true, true, 5, ".", "Kit_Inicial", "Bag");
                e.kits.create(backpackKit("Bag"));
                PlayerRefHolder.join(e, "Steve");
                eq(Status.KIT_DELIVERED, run(e, req("b-9", "Steve", Platform.JAVA, "Bag")).status(), "Bag");
                eq(1, e.game.backpackOwners.size(), "concedida");
            }
        });

        test("/dk give da mochila concede e recusa a segunda vez", () -> {
            try (Env e = new Env()) {
                KitData k = backpackKit("Mochila");
                var p = e.game.join("Steve", Platform.JAVA);
                eq(br.asthen.kitbridge.core.DeliveryService.DirectOutcome.DELIVERED, e.service.giveDirect(p, k, "admin"), "primeira");
                eq(br.asthen.kitbridge.core.DeliveryService.DirectOutcome.ALREADY_OWNED, e.service.giveDirect(p, k, "admin"), "segunda");
                ok(e.game.given.isEmpty(), "sem shulker vazia");
            }
        });
    }

    /** Tiny helper so the tests read well. */
    private static final class PlayerRefHolder {
        static void join(Env e, String name) {
            e.game.join(name, Platform.JAVA);
        }
    }
}
