package com.senne.imttech.gametest;

import com.senne.imttech.ImtTech;
import com.senne.imttech.registry.ModBlocks;
import com.senne.imttech.registry.ModItems;
import com.senne.imttech.security.SecurityCoreBlockEntity;
import com.senne.imttech.security.os.EventLog;
import com.senne.imttech.security.os.SecurityOs;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Tests voor de kleine dingen van hoofdstuk 140 (jouw lijst van 19 november) die geen eigen testbestand hebben. Wat bij
 * een bestaand onderwerp hoort, staat daar (de taal in LogicGameTests, het logboek in LogWatchGameTests, ...).
 *
 * Elke test gebruikt een naam van een bestaande groep ("batch"): een nieuwe naam zet alle groepen in een andere
 * volgorde, en dan vallen tests om die er niets mee te maken hebben (zie de uitleg bij de wiebeltests).
 */
@GameTestHolder(ImtTech.MODID)
@PrefixGameTestTemplate(false)
public final class Small140GameTests {
    private Small140GameTests() {}

    private static final String ARENA = "empty";

    private static void check(boolean ok, String message) {
        if (!ok) {
            throw new GameTestAssertException(message);
        }
    }

    // ================================================================ De Laser Turret kun je maken

    /**
     * Jouw wens: "je moet laser turrets kunnen maken". Het recept is dat van de Rocket Turret, met glowstone (de lens van de
     * laser) in plaats van de dispenser; het Raven Circuit blijft erin (jouw keuze van 25 september: een torentje maak je
     * met een onderdeel uit de bunker).
     *
     * Een Laser Turret die je weghakt, geeft zichzelf terug. Vroeger gaf hij wat ijzer en soms een chip: toen kon je hem
     * nog niet maken, en stond hij alleen in de toren en de bunker.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "security")
    public static void laser_turret_can_be_made_and_comes_back(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        ItemStack chip = new ItemStack(ModItems.COMPUTER_CHIP.get());
        CraftingInput grid = CraftingInput.of(3, 3, List.of(
                iron, new ItemStack(Items.GLOWSTONE), iron,
                chip, new ItemStack(ModItems.RAVEN_CIRCUIT.get()), chip,
                iron, new ItemStack(Items.OBSERVER), iron));
        ItemStack made = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, level)
                .map(recipe -> recipe.value().assemble(grid, level.registryAccess()))
                .orElse(ItemStack.EMPTY);
        check(made.is(ModItems.SECURITY_TURRET.get()) && made.getCount() == 1,
                "De crafting table maakt geen Laser Turret van ijzer, glowstone, chips, een Raven Circuit en een observer: " + made);
        check(level.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "security_turret")).isPresent(),
                "Het recept security_turret bestaat niet");

        // Zonder het Raven Circuit (een redstoneblok in het midden) lukt het niet: het torentje blijft achter de bunker.
        CraftingInput withoutCircuit = CraftingInput.of(3, 3, List.of(
                iron, new ItemStack(Items.GLOWSTONE), iron,
                chip, new ItemStack(Items.REDSTONE_BLOCK), chip,
                iron, new ItemStack(Items.OBSERVER), iron));
        check(level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, withoutCircuit, level).isEmpty(),
                "Een Laser Turret lukt ook zonder Raven Circuit");

        // Weghakken geeft het torentje zelf terug (één stuk), geen schroot.
        BlockPos pos = new BlockPos(3, 2, 3);
        helper.setBlock(pos, ModBlocks.SECURITY_TURRET.get());
        BlockPos abs = helper.absolutePos(pos);
        List<ItemStack> drops = Block.getDrops(level.getBlockState(abs), level, abs, level.getBlockEntity(abs));
        check(drops.size() == 1 && drops.getFirst().is(ModItems.SECURITY_TURRET.get()) && drops.getFirst().getCount() == 1,
                "Een weggehakte Laser Turret geeft niet zichzelf terug maar " + drops);
        helper.succeed();
    }

    // ================================================================ Het logboek: echte tijd, apparaat en groepen

    /**
     * Jouw wens: "logs verander aantal sec geleden naar datum + tijd ... er moet ook filter zijn voor sorteer op datum,
     * plaats... ook moet je kunnen zoeken op 1 specifiek device", en: "ik wil de echte datum en tijd van de server
     * bijvoorbeeld 19/11/26 - 22:18".
     *
     * Een regel van het logboek onthoudt de echte tijd (de klok van de server), zijn apparaat en de groepen van de keycard.
     * De app Logs krijgt ze van de server, toont de tijd in de tijdzone van je eigen pc, en sorteert en zoekt erop. Een
     * markering (when logged: met flag) houdt alles vast, bewaren en laden ook, en een logboek van voor dit hoofdstuk
     * laadt nog precies zoals het was.
     */
    @GameTest(template = ARENA, timeoutTicks = 100, batch = "security_os")
    public static void log_lines_keep_their_time_device_and_groups(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // De klok, met jouw eigen voorbeeld: 19 november 2026 om 21:18 UTC is 22:18 in België (wintertijd).
        long moment = ZonedDateTime.of(2026, 11, 19, 21, 18, 30, 0, ZoneOffset.UTC).toInstant().toEpochMilli();
        String belgium = EventLog.clock(moment, ZoneId.of("Europe/Brussels"));
        check(belgium.equals("19/11/26 - 22:18"), "De tijd in België is \"" + belgium + "\" in plaats van 19/11/26 - 22:18");
        check(EventLog.clock(moment, ZoneOffset.UTC).equals("19/11/26 - 21:18"), "De tijd in UTC klopt niet: " + EventLog.clock(moment, ZoneOffset.UTC));
        check(EventLog.clock(0, ZoneOffset.UTC).equals(EventLog.NO_CLOCK) && EventLog.NO_CLOCK.length() == belgium.length(),
                "Een regel zonder echte tijd toont geen streepjes van dezelfde lengte: " + EventLog.clock(0, ZoneOffset.UTC));

        ServerPlayer owner = ImtTechGameTests.makeSurvivalOwner(helper, new BlockPos(4, 3, 4), "log140-owner");
        SecurityCoreBlockEntity core = ImtTechGameTests.placeCore(helper, new BlockPos(2, 3, 2), owner);
        String cardLine = "Someone used card #1001 (staff, lab) at Lab door";
        long before = System.currentTimeMillis();
        core.logEvent(EventLog.Type.ENTRY, cardLine, "Lab door", List.of("staff", "lab"));
        core.logEvent(EventLog.Type.SYSTEM, "a plain line");
        long after = System.currentTimeMillis();
        EventLog.Entry card = entry(core.log(), cardLine);
        check(card.device().equals("Lab door") && card.groups().equals(List.of("staff", "lab")),
                "De regel kent zijn apparaat of groepen niet: " + card);
        check(card.wall() >= before && card.wall() <= after, "De echte tijd van de regel is niet die van nu: " + card.wall());
        EventLog.Entry plain = entry(core.log(), "a plain line");
        check(plain.device().isEmpty() && plain.groups().isEmpty() && plain.wall() >= before,
                "Een regel zonder apparaat kreeg er toch een, of geen tijd: " + plain);

        // Markeren houdt de tijd, het apparaat en de groepen.
        check(core.log().flag(card, "why"), "De regel markeren lukte niet");
        EventLog.Entry flagged = entry(core.log(), cardLine);
        check(flagged.flag().equals("why") && flagged.wall() == card.wall() && flagged.device().equals("Lab door")
                && flagged.groups().equals(List.of("staff", "lab")), "Na het markeren is de regel iets kwijt: " + flagged);

        // Bewaren en laden: alles komt terug.
        check(EventLog.load(core.log().save()).entries().equals(core.log().entries()), "Bewaren en laden veranderde het logboek");

        // Een logboek van voor dit hoofdstuk (alleen tijd, soort en tekst): laadt zonder tijd, apparaat en groepen, en
        // wordt ook weer zo bewaard (geen lege velden erbij).
        CompoundTag oldLine = new CompoundTag();
        oldLine.putLong("T", 1234L);
        oldLine.putString("K", "ENTRY");
        oldLine.putString("X", "tunnelsensor pressed Gate button");
        ListTag oldLog = new ListTag();
        oldLog.add(oldLine);
        EventLog old = EventLog.load(oldLog);
        EventLog.Entry oldEntry = old.entries().getFirst();
        check(oldEntry.wall() == 0 && oldEntry.device().isEmpty() && oldEntry.groups().isEmpty() && oldEntry.time() == 1234L,
                "Een oude regel laadt niet zoals hij was: " + oldEntry);
        CompoundTag again = old.save().getCompound(0);
        check(!again.contains("W") && !again.contains("D") && !again.contains("G"), "Een oude regel krijgt bij het bewaren lege velden: " + again);

        // De desktop: de app Logs krijgt de tijd (w), het apparaat (d) en de groepen (g), en nog altijd "ago" voor een spel
        // met een oudere versie van de mod.
        SecurityOs.open(owner, core.getBlockPos());
        CompoundTag shown = SecurityOs.snapshot(core, level, SecurityOs.session(owner), true);
        CompoundTag cardShown = null;
        CompoundTag plainShown = null;
        for (Tag element : shown.getList("log", Tag.TAG_COMPOUND)) {
            CompoundTag line = (CompoundTag) element;
            if (line.getString("x").equals(cardLine)) {
                cardShown = line;
            } else if (line.getString("x").equals("a plain line")) {
                plainShown = line;
            }
        }
        check(cardShown != null && plainShown != null, "De regels staan niet in wat de desktop krijgt");
        check(cardShown.getString("d").equals("Lab door") && cardShown.getString("g").equals("staff, lab")
                && cardShown.getLong("w") == card.wall() && cardShown.contains("ago") && cardShown.getString("f").equals("why"),
                "De desktop krijgt de tijd, het apparaat of de groepen niet: " + cardShown);
        check(!plainShown.contains("d") && !plainShown.contains("g") && plainShown.getLong("w") == plain.wall(),
                "Een regel zonder apparaat krijgt op de desktop toch een apparaat of groep: " + plainShown);
        helper.succeed();
    }

    /** De regel met precies deze tekst (de nieuwste als er meer zijn). */
    private static EventLog.Entry entry(EventLog log, String text) {
        return log.entries().reversed().stream().filter(entry -> entry.text().equals(text)).findFirst()
                .orElseThrow(() -> new GameTestAssertException("Geen regel \"" + text + "\" in het logboek"));
    }
}
