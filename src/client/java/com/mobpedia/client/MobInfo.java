package com.mobpedia.client;

import java.util.List;

import com.mobpedia.Mobpedia;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Данные одного моба в энциклопедии. Все тексты лежат в lang-файлах по ключам:
 *   mobpedia.mob.<id>.name
 *   mobpedia.mob.<id>.overview.1 .. N     - «Обзор»
 *   mobpedia.mob.<id>.behavior.1 .. N     - «Нрав»
 *   mobpedia.mob.<id>.item.1 .. N         - подписи к предметам («Добыча» / «Торговля»)
 *   mobpedia.mob.<id>.facts.1 .. N        - «Факты»
 *
 * Чтобы добавить нового моба: допиши его в all(), положи картинки
 * portrait_<id>.png (48x48) и icon_<id>.png (16x16) и добавь тексты в lang.
 */
public final class MobInfo {
    public enum Kind {
        PASSIVE("mobpedia.type.passive", 0x55FF55),
        NEUTRAL("mobpedia.type.neutral", 0xFFD34D);

        public final String key;
        public final int color;

        Kind(String key, int color) {
            this.key = key;
            this.color = color;
        }
    }

    public final String id;
    public final String registryId;
    public final int accent;            // фирменный цвет моба 0xRRGGBB
    public final Kind kind;
    public final float health, attack, speed;
    public final int overview, behavior, facts;
    public final String itemsSection;   // "drops" или "trade"
    public final List<ItemStack> items;
    public final boolean rising;        // искры поднимаются вверх (иначе мерцают на месте)
    public final Identifier portrait, icon;

    private MobInfo(String id, String registryId, int accent, Kind kind, float health, float attack, float speed,
                    int overview, int behavior, int facts, String itemsSection, List<ItemStack> items, boolean rising) {
        this.id = id;
        this.registryId = registryId;
        this.accent = accent;
        this.kind = kind;
        this.health = health;
        this.attack = attack;
        this.speed = speed;
        this.overview = overview;
        this.behavior = behavior;
        this.facts = facts;
        this.itemsSection = itemsSection;
        this.items = items;
        this.rising = rising;
        this.portrait = Mobpedia.id("textures/gui/portrait_" + id + ".png");
        this.icon = Mobpedia.id("textures/gui/icon_" + id + ".png");
    }

    public String nameKey() {
        return "mobpedia.mob." + id + ".name";
    }

    public String key(String section, int n) {
        return "mobpedia.mob." + id + "." + section + "." + n;
    }

    public String itemKey(int index) {
        return key("item", index + 1);
    }

    private static List<MobInfo> all;

    /** Список мобов. Создаётся лениво - когда реестры предметов уже готовы. */
    public static List<MobInfo> all() {
        if (all == null) {
            all = List.of(
                    new MobInfo("villager", "minecraft:villager", 0x17DD62, Kind.PASSIVE,
                            20f, 0f, 0.5f, 4, 4, 4, "trade",
                            List.of(new ItemStack(Items.EMERALD), new ItemStack(Items.COMPOSTER),
                                    new ItemStack(Items.GRINDSTONE), new ItemStack(Items.BELL),
                                    new ItemStack(Items.BREAD)),
                            false),
                    new MobInfo("cow", "minecraft:cow", 0xE0933F, Kind.PASSIVE,
                            10f, 0f, 0.2f, 4, 4, 4, "drops",
                            List.of(new ItemStack(Items.LEATHER), new ItemStack(Items.BEEF),
                                    new ItemStack(Items.COOKED_BEEF), new ItemStack(Items.MILK_BUCKET),
                                    new ItemStack(Items.WHEAT)),
                            false),
                    new MobInfo("enderman", "minecraft:enderman", 0xB14DFF, Kind.NEUTRAL,
                            40f, 7f, 0.3f, 4, 4, 4, "drops",
                            List.of(new ItemStack(Items.ENDER_PEARL), new ItemStack(Items.ENDER_EYE),
                                    new ItemStack(Items.CARVED_PUMPKIN), new ItemStack(Items.WATER_BUCKET)),
                            true));
        }
        return all;
    }
}
