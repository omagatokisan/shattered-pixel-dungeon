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
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Barrier;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Burning;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.ShieldBuff;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroSubClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Talent;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.ArmorAbility;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.abilities.cleric.AscendedForm;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.ClericSpell;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.GuidingLight;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.spells.SpiritForm;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Rat;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.ClassArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.ClericArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.armor.LeatherArmor;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.Artifact;
import com.shatteredpixel.shatteredpixeldungeon.items.artifacts.HolyTome;
import com.shatteredpixel.shatteredpixeldungeon.items.food.Food;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.Ring;
import com.shatteredpixel.shatteredpixeldungeon.items.rings.RingOfHaste;
import com.shatteredpixel.shatteredpixeldungeon.items.trinkets.CrackedSpyglass;
import com.shatteredpixel.shatteredpixeldungeon.items.weapon.melee.Cudgel;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.watabou.utils.Bundle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;

import static org.junit.jupiter.api.Assertions.*;

public class ArcaneGameTest {

	private static long artifactCharge(Artifact a) throws Exception {
		Field f = Artifact.class.getDeclaredField("charge");
		f.setAccessible(true);
		return f.getLong(a);
	}

	private static void setArtifactCharge(Artifact a, long value) throws Exception {
		Field f = Artifact.class.getDeclaredField("charge");
		f.setAccessible(true);
		f.setLong(a, value);
	}

	// ---------- every hero, Experienced and Shattered ----------

	@ParameterizedTest
	@EnumSource(HeroClass.class)
	void everyHeroStartsARun(HeroClass cls){
		HeadlessGame.newRun(cls, 12345);
		Hero hero = Dungeon.hero;
		assertNotNull(hero);
		assertEquals(cls, hero.heroClass);
		assertTrue(hero.HP > 0);
		assertFalse(Messages.get(HeroClass.class, cls.name()).startsWith("!!!"), "hero name text missing");
		assertFalse(cls.perks_desc().contains("!!!NO TEXT"), "perk text missing for " + cls);
		assertNotNull(cls.spritesheet());
		assertNotNull(cls.splashArt());
		assertTrue(cls.armorAbilities().length >= 2);
	}

	@ParameterizedTest
	@EnumSource(HeroClass.class)
	void everyHeroCanGenerateTheWholeDungeon(HeroClass cls){
		HeadlessGame.newRun(cls, 777 + cls.ordinal());
		for (int depth = 1; depth <= 26; depth++){
			Dungeon.depth = depth;
			Level level = Dungeon.newLevel();
			assertNotNull(level, "no level at depth " + depth);
			assertTrue(level.length() > 0);
			assertTrue(level.entrance() >= 0, "no entrance at depth " + depth);
		}
	}

	// ---------- the Cleric ----------

	@Test
	void clericStartingKit(){
		HeadlessGame.newRun(HeroClass.CLERIC, 1);
		Hero hero = Dungeon.hero;
		assertTrue(hero.belongings.weapon instanceof Cudgel, "cleric should start with a cudgel");
		assertTrue(hero.belongings.artifact instanceof HolyTome, "cleric should start with the holy tome equipped");
		assertTrue(hero.belongings.artifact.isIdentified());
		assertEquals(2, HeroClass.CLERIC.subClasses().length);
		assertEquals(HeroSubClass.PRIEST, HeroClass.CLERIC.subClasses()[0]);
		assertEquals(HeroSubClass.PALADIN, HeroClass.CLERIC.subClasses()[1]);
		assertEquals(3, HeroClass.CLERIC.armorAbilities().length);
		for (ArmorAbility a : HeroClass.CLERIC.armorAbilities()){
			assertEquals(3, a.talents().length - 1, "each ability has 3 talents plus heroic energy: " + a.getClass());
			assertFalse(a.name().contains("!!!"), "missing ability text " + a.getClass());
		}
	}

	@Test
	void clericTalentTreeIsComplete(){
		HeadlessGame.newRun(HeroClass.CLERIC, 2);
		Hero hero = Dungeon.hero;
		ArrayList<LinkedHashMap<Talent, Integer>> t = hero.talents;
		assertTrue(t.get(0).containsKey(Talent.SATIATED_SPELLS));
		assertTrue(t.get(0).containsKey(Talent.HOLY_INTUITION));
		assertTrue(t.get(0).containsKey(Talent.SEARING_LIGHT));
		assertTrue(t.get(0).containsKey(Talent.SHIELD_OF_LIGHT));
		assertTrue(t.get(1).containsKey(Talent.ENLIGHTENING_MEAL));
		assertTrue(t.get(1).containsKey(Talent.BLESS));
		assertTrue(t.get(2).containsKey(Talent.CLEANSE));
		assertTrue(t.get(2).containsKey(Talent.LIGHT_READING));
		for (LinkedHashMap<Talent, Integer> tier : t){
			for (Talent talent : tier.keySet()){
				assertFalse(talent.title().contains("!!!"), "missing talent title " + talent);
				assertFalse(talent.desc().contains("!!!"), "missing talent text " + talent);
			}
		}

		hero.subClass = HeroSubClass.PRIEST;
		Talent.initSubclassTalents(hero);
		assertTrue(hero.talents.get(2).containsKey(Talent.HOLY_LANCE));
		hero.subClass = HeroSubClass.PALADIN;
		hero.talents.get(2).clear();
		Talent.initClassTalents(hero);
		Talent.initSubclassTalents(hero);
		assertTrue(hero.talents.get(2).containsKey(Talent.LAY_ON_HANDS));
	}

	@Test
	void clericSpellsAreAvailableAndCostCharge(){
		HeadlessGame.newRun(HeroClass.CLERIC, 3);
		Hero hero = Dungeon.hero;
		ArrayList<ClericSpell> tier1 = ClericSpell.getSpellList(hero, 1);
		assertFalse(tier1.isEmpty(), "cleric must know tier 1 spells from the start");
		assertTrue(tier1.contains(GuidingLight.INSTANCE));
		for (ClericSpell s : tier1){
			assertTrue(s.chargeUse(hero) >= 0);
			assertFalse(s.name().contains("!!!"), "missing spell name " + s.getClass());
			assertFalse(s.desc().contains("!!!"), "missing spell text " + s.getClass());
		}
		//upgrading talents unlocks more spells
		hero.upgradeTalent(Talent.SHIELD_OF_LIGHT);
		assertTrue(ClericSpell.getSpellList(hero, 1).size() > tier1.size(), "shield of light talent should add a spell");
	}

	@Test
	void holyTomeRechargesAndSpendsCharge() throws Exception {
		HeadlessGame.newRun(HeroClass.CLERIC, 4);
		HolyTome tome = (HolyTome) Dungeon.hero.belongings.artifact;
		setArtifactCharge(tome, 0);
		tome.directCharge(1f);
		assertEquals(1, artifactCharge(tome));
		tome.spendCharge(1f);
		assertEquals(0, artifactCharge(tome));
	}

	@Test
	void clericPerkEatingChargesTheTome() throws Exception {
		HeadlessGame.newRun(HeroClass.CLERIC, 5);
		Hero hero = Dungeon.hero;
		HolyTome tome = (HolyTome) hero.belongings.artifact;
		setArtifactCharge(tome, 0);
		Talent.onFoodEaten(hero, 300f, new Food());
		assertEquals(1, artifactCharge(tome), "Arcane perk: eating gives the cleric 1 tome charge");
	}

	@Test
	void clericPerkSensesCursesBeforeEquipping(){
		HeadlessGame.newRun(HeroClass.CLERIC, 6);
		Hero hero = Dungeon.hero;
		LeatherArmor cursed = new LeatherArmor();
		cursed.cursed = true;
		cursed.cursedKnown = false;
		assertTrue(Talent.curseSensedOnEquip(hero, cursed));
		assertTrue(cursed.cursedKnown);
		//a second try is allowed, the hero now knows it is cursed
		assertFalse(Talent.curseSensedOnEquip(hero, cursed));

		HeadlessGame.newRun(HeroClass.WARRIOR, 6);
		LeatherArmor cursed2 = new LeatherArmor();
		cursed2.cursed = true;
		assertFalse(Talent.curseSensedOnEquip(Dungeon.hero, cursed2), "only the cleric has this perk");
	}

	@Test
	void clericArmorUpgrade(){
		HeadlessGame.newRun(HeroClass.CLERIC, 7);
		ClassArmor armor = ClassArmor.upgrade(Dungeon.hero, new LeatherArmor());
		assertTrue(armor instanceof ClericArmor);
	}

	@Test
	void clericHeroSurvivesSaveAndLoad() throws Exception {
		HeadlessGame.newRun(HeroClass.CLERIC, 8);
		Hero hero = Dungeon.hero;
		hero.upgradeTalent(Talent.SATIATED_SPELLS);
		hero.subClass = HeroSubClass.PALADIN;
		Bundle b = new Bundle();
		hero.storeInBundle(b);

		Hero loaded = new Hero();
		loaded.restoreFromBundle(Bundle.read(new java.io.ByteArrayInputStream(bundleBytes(b))));
		assertEquals(HeroClass.CLERIC, loaded.heroClass);
		assertEquals(HeroSubClass.PALADIN, loaded.subClass);
		assertEquals(1, loaded.pointsInTalent(Talent.SATIATED_SPELLS));
		assertTrue(loaded.belongings.artifact instanceof HolyTome);
	}

	private static byte[] bundleBytes(Bundle b) throws Exception {
		java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
		Bundle.write(b, out);
		return out.toByteArray();
	}

	// ---------- Shattered systems ported alongside the Cleric ----------

	@Test
	void ascendedFormShieldIsUsedBeforeBarrier(){
		HeadlessGame.newRun(HeroClass.CLERIC, 9);
		Hero hero = Dungeon.hero;
		Barrier barrier = Buff.affect(hero, Barrier.class);
		barrier.setShield(10);
		AscendedForm.AscendBuff ascend = Buff.affect(hero, AscendedForm.AscendBuff.class);
		ascend.setShield(10);
		long left = ShieldBuff.processDamage(hero, 5, new Rat());
		assertEquals(0, left);
		assertEquals(5, ascend.shielding(), "higher priority (ascended form) shield is consumed first");
		assertEquals(10, barrier.shielding());
	}

	@Test
	void hungerIgnoresShields(){
		HeadlessGame.newRun(HeroClass.CLERIC, 10);
		Hero hero = Dungeon.hero;
		Buff.affect(hero, Barrier.class).setShield(10);
		long left = ShieldBuff.processDamage(hero, 4, new com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Hunger());
		assertEquals(4, left);
	}

	@Test
	void buffsCanBeExtendedByMnemonicPrayer(){
		HeadlessGame.newRun(HeroClass.CLERIC, 11);
		Rat rat = new Rat();
		Burning burn = Buff.affect(rat, Burning.class);
		burn.reignite(rat, 4f);
		float before = burn.visualcooldown();
		burn.extend(3f);
		assertTrue(burn.visualcooldown() >= before, "burning should not get shorter when extended");
		Bundle b = new Bundle();
		burn.mnemonicExtended = true;
		burn.storeInBundle(b);
		Burning restored = new Burning();
		restored.restoreFromBundle(b);
		assertTrue(restored.mnemonicExtended, "mnemonic flag survives save/load");
	}

	@Test
	void spiritFormGrantsARingEffect(){
		HeadlessGame.newRun(HeroClass.CLERIC, 12);
		Hero hero = Dungeon.hero;
		long without = Ring.getBuffedBonus(hero, RingOfHaste.Haste.class);
		RingOfHaste ring = new RingOfHaste();
		ring.identify();
		SpiritForm.SpiritFormBuff buff = Buff.affect(hero, SpiritForm.SpiritFormBuff.class, 10f);
		buff.setEffect(ring);
		long with = Ring.getBuffedBonus(hero, RingOfHaste.Haste.class);
		assertTrue(with > without, "spirit form should act like wearing the ring (" + without + " -> " + with + ")");
	}

	@Test
	void crackedSpyglassIsGeneratedAndDescribed(){
		HeadlessGame.newRun(HeroClass.WARRIOR, 13);
		CrackedSpyglass spyglass = new CrackedSpyglass();
		spyglass.identify();
		assertFalse(spyglass.name().contains("!!!"));
		assertFalse(spyglass.statsDesc().contains("!!!"));
		assertEquals(0f, CrackedSpyglass.extraLootChance(-1));
		assertEquals(0.375f, CrackedSpyglass.extraLootChance(0), 0.0001f);
		boolean found = false;
		for (Class<?> c : com.shatteredpixel.shatteredpixeldungeon.items.Generator.Category.TRINKET.classes){
			if (c == CrackedSpyglass.class) found = true;
		}
		assertTrue(found, "spyglass must be in the trinket pool");
		assertEquals(com.shatteredpixel.shatteredpixeldungeon.items.Generator.Category.TRINKET.classes.length,
				com.shatteredpixel.shatteredpixeldungeon.items.Generator.Category.TRINKET.defaultProbs.length,
				"trinket probabilities must match the trinket list");
	}

	// ---------- Experienced content still works ----------

	@Test
	void experiencedBigNumbersStillWork(){
		HeadlessGame.newRun(HeroClass.WARRIOR, 14);
		Hero hero = Dungeon.hero;
		//(levelling up itself plays visual effects, so here we check the 64-bit storage directly)
		hero.exp = 5_000_000_000L;
		Bundle b = new Bundle();
		hero.storeInBundle(b);
		Hero loaded = new Hero();
		loaded.restoreFromBundle(b);
		assertEquals(5_000_000_000L, loaded.exp, "64-bit experience must survive save/load");
		Item cudgel = new Cudgel().upgrade(3_000_000);
		assertEquals(3_000_000, cudgel.level(), "Experienced upgrades past the int-ish range should still work");
	}

	@Test
	void experiencedCyclesGenerateLevels(){
		HeadlessGame.newRun(HeroClass.CLERIC, 15);
		Dungeon.cycle = 2;
		for (int depth = 1; depth <= 26; depth += 5){
			Dungeon.depth = depth;
			assertNotNull(Dungeon.newLevel());
		}
	}

	@Test
	void ratKingStillWorks(){
		HeadlessGame.newRun(HeroClass.RAT_KING, 16);
		assertEquals(HeroSubClass.KING, HeroClass.RAT_KING.subClasses()[0]);
		assertNotNull(Dungeon.hero.belongings.armor);
	}

	@Test
	void allHeroesHaveDistinctOrdinalsForAvatars(){
		//the victory screen picks avatar frames by class ordinal; the cleric was appended last
		assertEquals(6, HeroClass.CLERIC.ordinal());
		assertEquals(5, HeroClass.RAT_KING.ordinal());
	}

	static { Actor.clear(); }
	@SuppressWarnings("unused") private static Char unused;
}
