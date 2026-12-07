package com.redplanet.prefab;

import com.redplanet.network.PrefabBillPayload;
import com.redplanet.network.PrefabBillRequestPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * What each blueprint's kit needs in all, for the kit item's tooltip. Blueprints are data the server
 * reads, so the client asks for each once and keeps the answer for the session.
 */
public final class PrefabBills {
    /** On the client: answers received. An empty list is a blueprint the server does not have. */
    private static final Map<ResourceLocation, List<Prefabs.Cost>> KNOWN = new HashMap<>();
    /** On the client: asked, not answered yet. */
    private static final Set<ResourceLocation> ASKED = new HashSet<>();

    private PrefabBills() {}

    /** On the server: the bill for a blueprint, each group under its first (default) item, most first. */
    public static List<Prefabs.Cost> compute(ServerLevel level, ResourceLocation blueprint) {
        Map<Item, Integer> counts = new LinkedHashMap<>();
        Prefabs.load(level, blueprint).ifPresent(print -> {
            for (Prefabs.Entry entry : print.entries()) {
                Prefabs.Cost cost = Prefabs.cost(entry.state());
                if (cost != null) {
                    counts.merge(cost.item(), cost.count(), Integer::sum);
                }
            }
        });
        List<Prefabs.Cost> bill = new ArrayList<>();
        counts.forEach((item, count) -> bill.add(new Prefabs.Cost(item, count)));
        bill.sort((a, b) -> Integer.compare(b.count(), a.count()));
        return bill;
    }

    /** On the server: the answer to a request. */
    public static PrefabBillPayload answer(ServerLevel level, ResourceLocation blueprint) {
        List<ResourceLocation> items = new ArrayList<>();
        List<Integer> counts = new ArrayList<>();
        for (Prefabs.Cost cost : compute(level, blueprint)) {
            if (items.size() >= PrefabBillPayload.MAX) {
                break;
            }
            items.add(BuiltInRegistries.ITEM.getKey(cost.item()));
            counts.add(cost.count());
        }
        return new PrefabBillPayload(blueprint, items, counts);
    }

    /** On the client: the bill if known; otherwise asks the server for it (once) and returns null. */
    public static @Nullable List<Prefabs.Cost> get(ResourceLocation blueprint) {
        List<Prefabs.Cost> bill = KNOWN.get(blueprint);
        if (bill == null && ASKED.add(blueprint)) {
            PacketDistributor.sendToServer(new PrefabBillRequestPayload(blueprint));
        }
        return bill;
    }

    /** On the client: an answer arrived. */
    public static void accept(PrefabBillPayload payload) {
        List<Prefabs.Cost> bill = new ArrayList<>();
        for (int i = 0; i < payload.items().size() && i < payload.counts().size(); i++) {
            int count = payload.counts().get(i);
            BuiltInRegistries.ITEM.getOptional(payload.items().get(i))
                    .ifPresent(item -> bill.add(new Prefabs.Cost(item, count)));
        }
        KNOWN.put(payload.blueprint(), bill);
        ASKED.remove(payload.blueprint());
    }

    /** On the client, leaving a world: another server may have other blueprints. */
    public static void forget() {
        KNOWN.clear();
        ASKED.clear();
    }
}
