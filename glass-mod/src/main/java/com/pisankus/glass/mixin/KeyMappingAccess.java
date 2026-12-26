//? >=1.21.9
//? else
//~ package com.pisankus.glass.mixin;
//~
//~ import net.minecraft.client.KeyMapping;
//~ import org.spongepowered.asm.mixin.Mixin;
//~ import org.spongepowered.asm.mixin.gen.Accessor;
//~
//~ import java.util.Map;
//~
//~ @Mixin(KeyMapping.class)
//~ public interface KeyMappingAccess {
//~     @Accessor("CATEGORY_SORT_ORDER")
//~     static Map<String, Integer> pisankusGlass$categories() {
//~         throw new AssertionError();
//~     }
//~ }
//? end
