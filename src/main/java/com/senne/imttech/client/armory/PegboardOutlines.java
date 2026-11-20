package com.senne.imttech.client.armory;

import com.senne.imttech.armory.Pegboard;
import com.senne.imttech.armory.PegboardOutline;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Het geheugen van de omtrekken op de Pegboards (hoofdstuk 156, zie armory/PegboardOutline). Per wapen zoals het eruitziet
 * (het item met al zijn onderdelen, zijn magazijn, zijn vizier...) en per stand rekenen we de omtrek één keer uit, op de
 * achtergrond. Tot die klaar is (een paar beelden), heeft dat wapen nog geen omtrek. Zo hapert het spel niet als je een
 * armory vol wapens binnenloopt.
 */
final class PegboardOutlines {
    private PegboardOutlines() {}

    /** Zoveel omtrekken onthouden we hooguit (de langst niet gebruikte gaat eerst weg). */
    private static final int MAX = 256;

    /** Een wapen zoals het eruitziet, in een stand. Om op te zoeken zonder het item te kopiëren (dat gebeurt elk beeld). */
    private static final class Key {
        final ItemStack stack;
        final Pegboard.Turn turn;
        final int hash;

        Key(ItemStack stack, Pegboard.Turn turn) {
            this.stack = stack;
            this.turn = turn;
            this.hash = 31 * ItemStack.hashItemAndComponents(stack) + turn.ordinal();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && key.turn == turn && key.hash == hash
                    && ItemStack.isSameItemSameComponents(key.stack, stack);
        }

        @Override
        public int hashCode() {
            return hash;
        }
    }

    /**
     * Wat we van één omtrek weten. {@code done}: klaar met rekenen; {@code shape} is dan de omtrek, of null als het niet
     * lukte (dan tekenen we hem op de oude manier). De modellen waarmee hij gemaakt is: zijn die anders (na F3+T of een
     * ander resource pack), dan rekenen we opnieuw.
     */
    static final class Entry {
        final BakedModel model;
        final BakedModel likeModel;
        volatile boolean done;
        volatile @Nullable PegboardOutline shape;

        Entry(BakedModel model, BakedModel likeModel) {
            this.model = model;
            this.likeModel = likeModel;
        }
    }

    private static final Map<Key, Entry> CACHE = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, Entry> eldest) {
            return size() > MAX;
        }
    };

    /** De omtrek van dit wapen in deze stand, als we eraan begonnen zijn (met dezelfde modellen); anders null. */
    static @Nullable Entry get(ItemStack stack, Pegboard.Turn turn, BakedModel model, BakedModel likeModel) {
        Entry entry = CACHE.get(new Key(stack, turn));
        return entry != null && entry.model == model && entry.likeModel == likeModel ? entry : null;
    }

    /**
     * Begint aan de omtrek van dit wapen: {@code quads} zijn zijn vlakjes van voren gezien (8 getallen per vlakje, zie
     * PegboardOutline.trace), of null als het opvangen niet lukte. Het rekenen gebeurt op de achtergrond.
     */
    static void start(ItemStack stack, Pegboard.Turn turn, BakedModel model, BakedModel likeModel, float @Nullable [] quads) {
        Entry entry = new Entry(model, likeModel);
        CACHE.put(new Key(stack.copyWithCount(1), turn), entry);
        if (quads == null || quads.length < 8) {
            entry.done = true;
            return;
        }
        CompletableFuture.supplyAsync(() -> PegboardOutline.trace(quads, quads.length / 8, PegboardOutline.RESOLUTION,
                        PegboardOutline.TOLERANCE),
                        Util.backgroundExecutor())
                .whenComplete((shape, error) -> {
                    entry.shape = error == null ? shape : null;
                    entry.done = true;
                });
    }

    /** Alles vergeten (na het herladen van de modellen, of voor de rondleiding). */
    static void clear() {
        CACHE.clear();
    }
}
