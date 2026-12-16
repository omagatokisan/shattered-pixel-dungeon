/*
 * Arcane Pixel Dungeon - automated tests
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.shatteredpixel.shatteredpixeldungeon.arcane;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Hunger;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Goo;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat;
import com.shatteredpixel.shatteredpixeldungeon.arcane.ArcaneBalance.Data;
import com.shatteredpixel.shatteredpixeldungeon.arcane.ArcaneBalance.Layer;
import com.shatteredpixel.shatteredpixeldungeon.items.Generator;
import com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class ArcaneBalanceTest {

	@BeforeEach
	void clean(){
		HeadlessGame.newRun(HeroClass.WARRIOR, 4242);
		for (String p : ArcaneBalance.presets()) ArcaneBalance.deletePreset(p);
		ArcaneBalance.unloadPreset();
		ArcaneBalance.saveDevice(new Data());
		ArcaneBalance.setLayer(Layer.LIVE, new Data());
	}

	@AfterEach
	void tidy(){
		clean();
		SPDSettings.put(ArcaneLab.KEY_QUEST_DONE, false);
		SPDSettings.put(ArcaneLab.KEY_LAB_ON, false);
	}

	private static Data live(){ return ArcaneBalance.layer(Layer.LIVE).copy(); }

	@Test
	void valuesAreValidatedWithClearMessages(){
		assertNull(ArcaneBalance.validate("hp", "x1.5"));
		assertNull(ArcaneBalance.validate("hp", "=40"));
		assertNull(ArcaneBalance.validate("damage", "=5-10"));
		assertNull(ArcaneBalance.validate("loot", "=0.25"));
		assertNotNull(ArcaneBalance.validate("hp", "40"));
		assertNotNull(ArcaneBalance.validate("hp", "=5-10"));
		assertNotNull(ArcaneBalance.validate("damage", "=10-5"));
		assertNotNull(ArcaneBalance.validate("loot", "=2"));
		assertNotNull(ArcaneBalance.validate("speed", "x-1"));
	}

	@Test
	void textRoundTripsAndRejectsMistakes(){
		Data d = new Data();
		d.setStat("Rat", "hp", "x3");
		d.setStat("*", "damage", "x0.5");
		d.categories.put("POTION", 20f);
		d.items.computeIfAbsent("POTION", k -> new java.util.LinkedHashMap<>()).put("PotionOfHealing", 9f);
		Data back = Data.fromJson(d.toJson());
		assertEquals("x3", back.monsters.get("Rat").get("hp"));
		assertEquals("x0.5", back.monsters.get("*").get("damage"));
		assertEquals(20f, back.categories.get("POTION"));
		assertEquals(9f, back.items.get("POTION").get("PotionOfHealing"));

		assertThrows(IllegalArgumentException.class, () -> Data.fromJson("{ monsters: { NotAMonster: { hp: x2 } } }"));
		assertThrows(IllegalArgumentException.class, () -> Data.fromJson("{ monsters: { Rat: { hitpoints: x2 } } }"));
		assertThrows(IllegalArgumentException.class, () -> Data.fromJson("{ monsters: { Rat: { hp: 2 } } }"));
		assertThrows(IllegalArgumentException.class, () -> Data.fromJson("{ drops: { categories: { SHOES: 3 } } }"));
		assertThrows(IllegalArgumentException.class, () -> Data.fromJson("{ drops: { items: { POTION: { Sword: 3 } } } }"));
		assertThrows(IllegalArgumentException.class, () -> Data.fromJson("{ broken"));
		assertTrue(Data.fromJson("").isEmpty());
	}

	@Test
	void monsterHpXpSpeedAndLootApplyOnSpawn(){
		Rat plain = new Rat();
		long baseHT = plain.HT;
		Data d = live();
		d.setStat("Rat", "hp", "x2");
		d.setStat("Rat", "exp", "=50");
		d.setStat("Rat", "speed", "x2");
		d.setStat("Rat", "loot", "=1");
		ArcaneBalance.setLayer(Layer.LIVE, d);
		Rat r = new Rat();
		ArcaneBalance.onMobSpawn(r);
		assertEquals(baseHT * 2, r.HT);
		assertEquals(r.HT, r.HP);
		assertEquals(50, r.EXP);
		assertEquals(2f, r.getBaseSpeed(), 0.001);
		assertEquals(1f, r.getBaseLootChance(), 0.001);
	}

	@Test
	void combatStatsApplyLiveAndOnlyToMonsters(){
		Data d = live();
		d.setStat("Rat", "damage", "=7-7");
		d.setStat("Rat", "accuracy", "x3");
		d.setStat("*", "armor", "=0");
		ArcaneBalance.setLayer(Layer.LIVE, d);
		Rat r = new Rat();
		assertEquals(7, ArcaneBalance.damage(r, 2), 0.001);
		assertEquals(30f, ArcaneBalance.accuracy(r, 10f), 0.001);
		assertEquals(0, ArcaneBalance.armor(new Goo(), 9));
		assertEquals(5, ArcaneBalance.damage(Dungeon.hero, 5), 0.001);
		assertEquals(10f, ArcaneBalance.evasion(Dungeon.hero, 10f), 0.001);
	}

	@Test
	void classRuleBeatsTheAllMonstersRuleAndHigherLayersWin(){
		Data dev = new Data();
		dev.setStat("*", "hp", "x2");
		dev.setStat("Rat", "hp", "x3");
		ArcaneBalance.saveDevice(dev);
		assertEquals("x3", ArcaneBalance.rule(Rat.class, "hp"));
		assertEquals("x2", ArcaneBalance.rule(Goo.class, "hp"));

		Data lv = live();
		lv.setStat("Rat", "hp", "x5");
		ArcaneBalance.setLayer(Layer.LIVE, lv);
		assertEquals("x5", ArcaneBalance.rule(Rat.class, "hp"));
		assertEquals(Layer.LIVE, ArcaneBalance.sourceOf("Rat", "hp"));
		assertEquals(Layer.DEVICE, ArcaneBalance.sourceOf("*", "hp"));
	}

	@Test
	void liveEditsEndWithTheRunButGameDataStays(){
		Data lv = live(); lv.setStat("Rat", "hp", "x5");
		ArcaneBalance.setLayer(Layer.LIVE, lv);
		Data dev = new Data(); dev.setStat("Goo", "hp", "x2");
		ArcaneBalance.saveDevice(dev);
		HeadlessGame.newRun(HeroClass.MAGE, 99);
		assertNull(ArcaneBalance.rule(Rat.class, "hp"));
		assertEquals("x2", ArcaneBalance.rule(Goo.class, "hp"));
	}

	@Test
	void presetsSaveLoadUnloadAndDelete(){
		Data p = new Data(); p.setStat("Rat", "damage", "x4");
		ArcaneBalance.savePreset("Hard Rats!", p);
		assertTrue(ArcaneBalance.presets().contains("Hard Rats"));
		ArcaneBalance.loadPreset("Hard Rats");
		assertEquals("Hard Rats", ArcaneBalance.presetName());
		assertEquals("x4", ArcaneBalance.rule(Rat.class, "damage"));
		ArcaneBalance.unloadPreset();
		assertNull(ArcaneBalance.rule(Rat.class, "damage"));
		ArcaneBalance.deletePreset("Hard Rats");
		assertFalse(ArcaneBalance.presets().contains("Hard Rats"));
	}

	@Test
	void dropTablesChangeAndResetCleanly(){
		float potionFirst = Generator.Category.POTION.firstProb;
		int heal = ArcaneBalance.itemIndex(Generator.Category.POTION, "PotionOfHealing");
		assertTrue(heal >= 0);
		float healDefault = Generator.Category.POTION.defaultProbs[heal];

		Data d = live();
		d.categories.put("POTION", 30f);
		d.items.computeIfAbsent("POTION", k -> new java.util.LinkedHashMap<>()).put("PotionOfHealing", 0f);
		ArcaneBalance.setLayer(Layer.LIVE, d);
		assertEquals(30f, Generator.Category.POTION.firstProb);
		assertEquals(0f, Generator.Category.POTION.defaultProbs[heal]);

		//with healing at weight 0 it never drops from the potion table
		for (int i = 0; i < 300; i++){
			assertFalse(Generator.random(Generator.Category.POTION) instanceof PotionOfHealing);
		}

		ArcaneBalance.setLayer(Layer.LIVE, new Data());
		assertEquals(potionFirst, Generator.Category.POTION.firstProb);
		assertEquals(healDefault, Generator.Category.POTION.defaultProbs[heal]);
	}

	@Test
	void editedBalanceSurvivesLevelGeneration(){
		Data d = live();
		d.setStat("*", "hp", "x10");
		ArcaneBalance.setLayer(Layer.LIVE, d);
		Dungeon.depth = 2;
		Level level = Dungeon.newLevel();
		assertFalse(level.mobs.isEmpty());
	}

	@Test
	void labSwitchesOnlyWorkWhileTheLabIsOpen(){
		SPDSettings.put(ArcaneLab.KEY_GOD, true);
		SPDSettings.put(ArcaneLab.KEY_NOHUNGER, true);
		assertFalse(ArcaneLab.god());
		ArcaneLab.completeQuest();
		ArcaneLab.setEnabled(true);
		assertTrue(ArcaneLab.god());
		assertTrue(ArcaneLab.noHunger());
		ArcaneLab.setEnabled(false);
		assertFalse(ArcaneLab.god());
		SPDSettings.put(ArcaneLab.KEY_GOD, false);
		SPDSettings.put(ArcaneLab.KEY_NOHUNGER, false);
	}

	@Test
	void unknownStatsAreRefused(){
		Data d = new Data();
		assertThrows(IllegalArgumentException.class, () -> d.setStat("Rat", "hp", "lots"));
		d.setStat("Rat", "hp", "x2");
		d.setStat("Rat", "hp", "");
		assertTrue(d.isEmpty());
	}
}
