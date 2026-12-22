package com.mobpedia.client;

import com.mobpedia.Mobpedia;
import com.mobpedia.MobpediaItem;
import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;

/** Клиентская часть: клавиша K, команда /mobpedia и открытие меню книгой. */
public class MobpediaClient implements ClientModInitializer {
	public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Mobpedia.id("main"));

	/** Клавиша открытия меню (по умолчанию K, меняется в настройках управления). */
	public static final KeyMapping OPEN = KeyMappingHelper.registerKeyMapping(
			new KeyMapping("key.mobpedia.open", InputConstants.Type.KEYBOARD, InputConstants.KEY_K, CATEGORY));

	/** Команда /mobpedia выполняется из чата, поэтому меню открываем на следующем тике. */
	private static boolean pendingOpen = false;

	@Override
	public void onInitializeClient() {
		MobpediaItem.clientOpener = MobpediaClient::open;

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (OPEN.consumeClick()) {
				if (client.gui.screen() == null && client.player != null) {
					open();
				}
			}
			if (pendingOpen && client.gui.screen() == null && client.player != null) {
				pendingOpen = false;
				open();
			}
		});

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, buildContext) ->
				dispatcher.register(ClientCommands.literal("mobpedia").executes(context -> {
					pendingOpen = true;
					return 1;
				})));
	}

	public static void open() {
		Minecraft.getInstance().gui.setScreen(new MobpediaScreen());
	}
}
