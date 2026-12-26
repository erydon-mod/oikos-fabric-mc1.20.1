package com.oliver.oikos;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

public final class Oikos implements ModInitializer {
    public static final String MOD_ID = "oikos";
    public static final List<String> WOODS = List.of("walnut", "oak");

    public static List<CabinetBlock> CABINETS = List.of();
    public static List<PanellingBlock> PANELLING = List.of();
    public static List<TableBlock> TABLES = List.of();
    public static List<ChairBlock> CHAIRS = List.of();

    @Override
    public void onInitialize() {
        FamilyCompatibility.check();
        var furniture = new ArrayList<Item>();
        for (BookBinding binding : BookBinding.values()) {
            // Preserve the original shelf, shelf, door, door registry and creative ordering.
            var cases = new LinkedHashMap<String, BookshelfBlock>();
            for (String wood : WOODS) {
                String id = binding.shelfId(wood);
                var shelf = new BookshelfBlock(AbstractBlock.Settings.copy(Blocks.BOOKSHELF));
                cases.put(id, shelf);
                furniture.add(registerItem(id, shelf));
            }
            cases.forEach((id, shelf) -> furniture.add(registerItem(id + "_door",
                    new BookshelfDoorBlock(AbstractBlock.Settings.copy(Blocks.BOOKSHELF), shelf))));
        }
        var cabinets = new ArrayList<CabinetBlock>();
        for (String wood : WOODS) {
            for (String style : List.of("modern", "georgian", "gothic", "glazed")) {
                var cabinet = CabinetBlock.create(AbstractBlock.Settings.copy(Blocks.BOOKSHELF), wood, style);
                cabinets.add(cabinet);
                furniture.add(registerItem(wood + "_" + style + "_cabinet", cabinet));
            }
        }
        CABINETS = List.copyOf(cabinets);
        var panels = new ArrayList<PanellingBlock>();
        for (String wood : WOODS) {
            for (String style : List.of("modern", "gothic", "georgian")) {
                var panel = PanellingBlock.create(AbstractBlock.Settings.copy(Blocks.BOOKSHELF), wood, style);
                panels.add(panel);
                furniture.add(registerItem(wood + "_" + style + "_panelling", panel));
            }
        }
        PANELLING = List.copyOf(panels);
        var chairs = new ArrayList<ChairBlock>();
        for (var design : ChairBlock.Design.values()) {
            for (String wood : WOODS) {
                var chair = new ChairBlock(AbstractBlock.Settings.copy(Blocks.BOOKSHELF), wood, design);
                chairs.add(chair);
                furniture.add(registerItem(chair.path(), chair));
            }
        }
        CHAIRS = List.copyOf(chairs);
        var tables = new ArrayList<TableBlock>();
        for (String style : List.of("modern", "georgian", "gothic")) {
            for (String wood : WOODS) {
                var table = new TableBlock(AbstractBlock.Settings.copy(Blocks.BOOKSHELF), wood, style);
                tables.add(table);
                furniture.add(registerItem(table.path(), table));
            }
        }
        TABLES = List.copyOf(tables);
        Registry.register(Registries.ITEM_GROUP, new Identifier(MOD_ID, "furniture"),
                FabricItemGroup.builder()
                        .displayName(Text.translatable("itemGroup.oikos.furniture"))
                        .icon(furniture.get(0)::getDefaultStack)
                        .entries((context, entries) -> furniture.forEach(entries::add))
                        .build());
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FUNCTIONAL)
                .register(entries -> furniture.forEach(entries::add));
    }

    private static Item registerItem(String path, Block furniture) {
        Identifier id = new Identifier(MOD_ID, path);
        Block block = Registry.register(Registries.BLOCK, id, furniture);
        return Registry.register(Registries.ITEM, id, new BlockItem(block, new Item.Settings()));
    }
}
