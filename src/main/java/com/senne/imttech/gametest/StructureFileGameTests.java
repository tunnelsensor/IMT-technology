package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.dla.DlaRoutes;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Elk kamerbestand van elk gebouw nagekeken. Een bouwwereld met oude kavels kan bij {@code /bw save} oude namen
 * terugschrijven: dan verwijst een kist naar een loottabel die niet meer bestaat (hij blijft leeg), of herkent het spel
 * de markering van een bewaker niet (hij komt er niet).
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class StructureFileGameTests {
    private static final Pattern OLD_NAME = Pattern.compile("biebia|(?<![a-z])raven", Pattern.CASE_INSENSITIVE);

    @GameTest(template = "empty", timeoutTicks = 40, batch = "rooms")
    public static void structure_files_have_working_chests_and_guards(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var files = server.getResourceManager().listResources("structure",
                id -> id.getNamespace().equals(ImtTech.MODID) && id.getPath().endsWith(".nbt"));
        List<String> problems = new ArrayList<>();
        int chests = 0;
        int markers = 0;
        for (var file : files.entrySet()) {
            String name = file.getKey().getPath();
            List<String[]> strings = new ArrayList<>();
            try (InputStream in = ((Resource) file.getValue()).open()) {
                collect("", NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap()), strings);
            } catch (IOException e) {
                problems.add(name + ": " + e.getMessage());
            }
            for (String[] entry : strings) {
                if (OLD_NAME.matcher(entry[1]).find()) {
                    problems.add(name + ": oude naam in " + entry[0]);
                }
                if (entry[0].equals("LootTable")) {
                    chests++;
                    ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse(entry[1]));
                    if (server.reloadableRegistries().getLootTable(key) == LootTable.EMPTY) {
                        problems.add(name + ": loottabel bestaat niet: " + entry[1]);
                    }
                }
                if (entry[0].equals("metadata") && !entry[1].isEmpty()) {
                    markers++;
                    String marker = entry[1].toLowerCase(Locale.ROOT);
                    if (!DlaRoutes.isSoldier(marker) && !DlaRoutes.isGuard(marker) && !DlaRoutes.isEntry(marker)) {
                        problems.add(name + ": onbekende markering " + entry[1]);
                    }
                }
            }
        }
        if (chests == 0 || markers == 0) {
            helper.fail("Niets gevonden om na te kijken: " + chests + " kisten, " + markers + " markeringen");
        }
        if (!problems.isEmpty()) {
            helper.fail(String.join("; ", problems.stream().distinct().limit(8).toList()));
        }
        helper.succeed();
    }

    /** Elke tekst in de boom, met de naam van het veld waar hij in staat. */
    private static void collect(String key, Tag tag, List<String[]> out) {
        if (tag instanceof CompoundTag compound) {
            for (String child : compound.getAllKeys()) {
                collect(child, compound.get(child), out);
            }
        } else if (tag instanceof ListTag list) {
            for (Tag child : list) {
                collect(key, child, out);
            }
        } else if (tag instanceof StringTag text) {
            out.add(new String[] {key, text.getAsString()});
        }
    }
}
