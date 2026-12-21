package com.mobpedia;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;

/**
 * Мобопедия - энциклопедия мобов с красивым меню.
 * Общая часть (и клиент, и сервер): предмет-книга и вкладка творческого режима.
 * Меню рисуется в src/client (пакет com.mobpedia.client).
 */
public class Mobpedia implements ModInitializer {
	public static final String MOD_ID = "mobpedia";

	public static final ResourceKey<Item> BOOK_KEY = ResourceKey.create(Registries.ITEM, id("mobpedia"));
	/** Книга «Мобопедия»: ПКМ - открыть меню. */
	public static final Item MOBPEDIA_BOOK = new MobpediaItem(
			new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON).setId(BOOK_KEY));

	@Override
	public void onInitialize() {
		Registry.register(BuiltInRegistries.ITEM, BOOK_KEY, MOBPEDIA_BOOK);
		CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
				.register(content -> content.accept(MOBPEDIA_BOOK));
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
