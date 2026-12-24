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

    @Override
    public void onInitialize() {
        FamilyCompatibility.check();
        var shelves = new ArrayList<Item>();
        for (BookBinding binding : BookBinding.values()) {
            // Preserve the original shelf, shelf, door, door registry and creative ordering.
            var cases = new LinkedHashMap<String, BookshelfBlock>();
            for (String wood : WOODS) {
                String id = binding.shelfId(wood);
                var shelf = new BookshelfBlock(AbstractBlock.Settings.copy(Blocks.BOOKSHELF));
                cases.put(id, shelf);
                shelves.add(bookshelf(id, shelf));
            }
            cases.forEach((id, shelf) -> shelves.add(bookshelf(id + "_door",
                    new BookshelfDoorBlock(AbstractBlock.Settings.copy(Blocks.BOOKSHELF), shelf))));
        }
        Registry.register(Registries.ITEM_GROUP, new Identifier(MOD_ID, "furniture"),
                FabricItemGroup.builder()
                        .displayName(Text.translatable("itemGroup.oikos.furniture"))
                        .icon(shelves.get(0)::getDefaultStack)
                        .entries((context, entries) -> shelves.forEach(entries::add))
                        .build());
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FUNCTIONAL)
                .register(entries -> shelves.forEach(entries::add));
    }

    private static Item bookshelf(String path, BookshelfBlock shelf) {
        Identifier id = new Identifier(MOD_ID, path);
        Block block = Registry.register(Registries.BLOCK, id, shelf);
        return Registry.register(Registries.ITEM, id, new BlockItem(block, new Item.Settings()));
    }
}
