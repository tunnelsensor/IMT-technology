package com.senne.imttech.jei;

import com.senne.imttech.ImtTech;
import com.senne.imttech.armor.ArmorRecipe;
import com.senne.imttech.armor.ArmorRegistry;
import com.senne.imttech.guns.GunsmithRecipe;
import com.senne.imttech.plastic.CableMaterials;
import com.senne.imttech.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.minecraft.world.level.material.Fluids;

/**
 * Hoofdstuk 153: de koppeling met JEI (het receptenboek). Alleen als JEI er is: JEI zoekt zelf naar deze klasse
 * (de annotatie {@link JeiPlugin}); zonder JEI wordt hij nooit geladen, en de mod werkt zoals altijd.
 *
 * Wat JEI hierdoor laat zien (jouw wens: "nu kun je in JEI niet zien hoe je polymer maakt"):
 * <ul>
 *   <li>de recepten van de <b>Gunsmith Table</b> (hoofdstuk 78; ook de onderdelen van de lasergeweren, dus de
 *       <b>Laser Workbench</b> staat erbij als plek om ze te maken) en van de <b>Armor Workbench</b> (hoofdstuk 111);</li>
 *   <li>de <b>Polymerizer</b> (hoofdstuk 85: kool en water worden polymeer) en de <b>Crusher</b> (hoofdstuk 11, 76 en 85:
 *       buskruit, koperstaaf), die in de code zitten en niet in een receptbestand;</li>
 *   <li>de <b>Electric Furnace</b> als plek voor alle gewone smeltrecepten;</li>
 *   <li>bij de <b>Reloading Bench</b> en de <b>Suit Workbench</b> een korte uitleg (ze hebben geen receptenlijst).</li>
 * </ul>
 */
@JeiPlugin
public class ImtJeiPlugin implements IModPlugin {
    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ImtTech.MODID, "jei");

    public static final RecipeType<RecipeHolder<GunsmithRecipe>> GUNSMITHING =
            RecipeType.createFromVanilla(com.senne.imttech.registry.ModRecipes.GUNSMITHING.get());
    public static final RecipeType<RecipeHolder<ArmorRecipe>> ARMORING =
            RecipeType.createFromVanilla(ArmorRegistry.ARMORING.get());
    public static final RecipeType<PolymerRecipe> POLYMERIZING =
            RecipeType.create(ImtTech.MODID, "polymerizing", PolymerRecipe.class);
    public static final RecipeType<CrushRecipe> CRUSHING =
            RecipeType.create(ImtTech.MODID, "crushing", CrushRecipe.class);

    /** Wat de Polymerizer doet met één kool (de getallen komen uit de config). */
    public record PolymerRecipe(ItemStack coal, int waterMb, ItemStack polymer, int ticks) {}

    /** Wat de Crusher van één ding maakt. */
    public record CrushRecipe(List<ItemStack> inputs, ItemStack result) {}

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new ListCategory<>(gui, GUNSMITHING, "jei.imttech.gunsmithing", new ItemStack(ModItems.GUNSMITH_TABLE.get()),
                        r -> r.value().ingredients(), r -> r.value().result()),
                new ListCategory<>(gui, ARMORING, "jei.imttech.armoring",
                        new ItemStack(ArmorRegistry.ARMOR_WORKBENCH.get()),
                        r -> r.value().ingredients(), r -> r.value().result()),
                new PolymerCategory(gui),
                new CrushCategory(gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        var manager = level.getRecipeManager();
        registration.addRecipes(GUNSMITHING, GunsmithRecipe.all(manager));
        registration.addRecipes(ARMORING, ArmorRecipe.allArmor(manager));
        registration.addRecipes(POLYMERIZING, List.of(new PolymerRecipe(new ItemStack(Items.COAL),
                CableMaterials.waterPerCoal(), new ItemStack(ModItems.POLYMER.get(), CableMaterials.polymerPerCoal()),
                CableMaterials.ticks())));
        List<CrushRecipe> crush = new ArrayList<>();
        crush.add(new CrushRecipe(List.of(new ItemStack(Items.GUNPOWDER)),
                new ItemStack(ModItems.CRUSHED_GUNPOWDER.get(), com.senne.imttech.guns.CrushedGunpowderItem.perGunpowder())));
        crush.add(new CrushRecipe(List.of(new ItemStack(Items.COPPER_INGOT)),
                new ItemStack(ModItems.COPPER_WIRE.get(), CableMaterials.wirePerIngot())));
        crush.add(new CrushRecipe(List.of(new ItemStack(ModItems.CRACKED_BLOCK.get())),
                new ItemStack(ModItems.BLOCK_POWDER.get())));
        registration.addRecipes(CRUSHING, crush);

        registration.addItemStackInfo(new ItemStack(ModItems.RELOADING_BENCH.get()),
                Component.translatable("jei.imttech.info.reloading_bench"));
        registration.addItemStackInfo(new ItemStack(ModItems.SUIT_WORKBENCH.get()),
                Component.translatable("jei.imttech.info.suit_workbench"));
        registration.addItemStackInfo(new ItemStack(ModItems.COMPACTOR.get()),
                Component.translatable("jei.imttech.info.compactor"));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(ModItems.GUNSMITH_TABLE.get()), GUNSMITHING);
        registration.addRecipeCatalyst(new ItemStack(ModItems.LASER_WORKBENCH.get()), GUNSMITHING);
        registration.addRecipeCatalyst(new ItemStack(ArmorRegistry.ARMOR_WORKBENCH.get()), ARMORING);
        registration.addRecipeCatalyst(new ItemStack(ModItems.POLYMERIZER.get()), POLYMERIZING);
        registration.addRecipeCatalyst(new ItemStack(ModItems.CRUSHER.get()), CRUSHING);
        registration.addRecipeCatalyst(new ItemStack(ModItems.ELECTRIC_FURNACE.get()), RecipeTypes.SMELTING);
    }

    // ================================================================ De tekeningen

    /** Een lijst van ingrediënten met aantal, een pijl en het resultaat (de werkbanken). */
    private static final class ListCategory<T> implements IRecipeCategory<T> {
        private final RecipeType<T> type;
        private final String titleKey;
        private final IDrawable icon;
        private final IDrawable background;
        private final java.util.function.Function<T, List<SizedIngredient>> ingredients;
        private final java.util.function.Function<T, ItemStack> result;

        ListCategory(IGuiHelper gui, RecipeType<T> type, String titleKey, ItemStack icon,
                java.util.function.Function<T, List<SizedIngredient>> ingredients,
                java.util.function.Function<T, ItemStack> result) {
            this.type = type;
            this.titleKey = titleKey;
            this.icon = gui.createDrawableItemStack(icon);
            this.background = gui.createBlankDrawable(138, 22);
            this.ingredients = ingredients;
            this.result = result;
        }

        @Override public RecipeType<T> getRecipeType() { return type; }
        @Override public Component getTitle() { return Component.translatable(titleKey); }
        @Override public int getWidth() { return background.getWidth(); }
        @Override public int getHeight() { return background.getHeight(); }
        @Override public IDrawable getIcon() { return icon; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, T recipe, IFocusGroup focuses) {
            int x = 1;
            for (SizedIngredient in : ingredients.apply(recipe)) {
                builder.addSlot(RecipeIngredientRole.INPUT, x, 3).addItemStacks(List.of(in.getItems()));
                x += 18;
            }
            builder.addSlot(RecipeIngredientRole.OUTPUT, 119, 3).addItemStack(result.apply(recipe));
        }

        @Override
        public void draw(T recipe, mezz.jei.api.gui.ingredient.IRecipeSlotsView view, GuiGraphics g, double mx, double my) {
            g.drawString(Minecraft.getInstance().font, "\u2192", 104, 7, 0xFF808080, false);
        }
    }

    /** Kool + water wordt polymeer. */
    private static final class PolymerCategory implements IRecipeCategory<PolymerRecipe> {
        private final IDrawable icon;
        private final IDrawable background;

        PolymerCategory(IGuiHelper gui) {
            this.icon = gui.createDrawableItemStack(new ItemStack(ModItems.POLYMERIZER.get()));
            this.background = gui.createBlankDrawable(138, 34);
        }

        @Override public RecipeType<PolymerRecipe> getRecipeType() { return POLYMERIZING; }
        @Override public Component getTitle() { return Component.translatable("jei.imttech.polymerizing"); }
        @Override public int getWidth() { return background.getWidth(); }
        @Override public int getHeight() { return background.getHeight(); }
        @Override public IDrawable getIcon() { return icon; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, PolymerRecipe r, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 1, 3).addItemStack(r.coal());
            builder.addSlot(RecipeIngredientRole.INPUT, 21, 3)
                    .addFluidStack(Fluids.WATER, r.waterMb());
            builder.addSlot(RecipeIngredientRole.OUTPUT, 119, 3).addItemStack(r.polymer());
        }

        @Override
        public void draw(PolymerRecipe r, mezz.jei.api.gui.ingredient.IRecipeSlotsView view, GuiGraphics g, double mx, double my) {
            var font = Minecraft.getInstance().font;
            g.drawString(font, "\u2192", 104, 7, 0xFF808080, false);
            g.drawString(font, Component.translatable("jei.imttech.polymerizing.time", r.ticks() / 20.0), 1, 24, 0xFF808080, false);
        }
    }

    /** Eén ding erin, het resultaat eruit (de Crusher). */
    private static final class CrushCategory implements IRecipeCategory<CrushRecipe> {
        private final IDrawable icon;
        private final IDrawable background;

        CrushCategory(IGuiHelper gui) {
            this.icon = gui.createDrawableItemStack(new ItemStack(ModItems.CRUSHER.get()));
            this.background = gui.createBlankDrawable(138, 22);
        }

        @Override public RecipeType<CrushRecipe> getRecipeType() { return CRUSHING; }
        @Override public Component getTitle() { return Component.translatable("jei.imttech.crushing"); }
        @Override public int getWidth() { return background.getWidth(); }
        @Override public int getHeight() { return background.getHeight(); }
        @Override public IDrawable getIcon() { return icon; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, CrushRecipe r, IFocusGroup focuses) {
            builder.addSlot(RecipeIngredientRole.INPUT, 1, 3).addItemStacks(r.inputs());
            builder.addSlot(RecipeIngredientRole.OUTPUT, 119, 3).addItemStack(r.result());
        }

        @Override
        public void draw(CrushRecipe r, mezz.jei.api.gui.ingredient.IRecipeSlotsView view, GuiGraphics g, double mx, double my) {
            g.drawString(Minecraft.getInstance().font, "\u2192", 104, 7, 0xFF808080, false);
        }
    }
}
