package com.example.vortexorb;

import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(VortexOrb.ID);

    public static final DeferredItem<Item> COLOR_PALETTE =
            ITEMS.register("color_palette", PaletteItem::new);

    private ModItems() {}
}
