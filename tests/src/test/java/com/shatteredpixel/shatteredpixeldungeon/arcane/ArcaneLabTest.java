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
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.ScribeOfTheRat;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.ShopRoom;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static com.shatteredpixel.shatteredpixeldungeon.arcane.ArcaneLab.Dir.*;
import static org.junit.jupiter.api.Assertions.*;

public class ArcaneLabTest {

	@BeforeEach
	void resetLab(){
		HeadlessGame.start();
		SPDSettings.put(ArcaneLab.KEY_QUEST_DONE, false);
		SPDSettings.put(ArcaneLab.KEY_LAB_ON, false);
		ArcaneLab.resetRite();
	}

	private static boolean walkRite(){
		boolean done = false;
		for (ArcaneLab.Dir d : ArcaneLab.RITE) done = ArcaneLab.push(d);
		return done;
	}

	@Test
	void riteMeansNothingBeforeTheQuest(){
		assertFalse(walkRite());
		assertFalse(ArcaneLab.enabled());
	}

	@Test
	void riteOpensAndClosesTheLabAfterTheQuest(){
		ArcaneLab.completeQuest();
		assertTrue(ArcaneLab.questDone());
		assertTrue(walkRite());
		assertTrue(ArcaneLab.enabled());
		assertTrue(walkRite());
		assertFalse(ArcaneLab.enabled());
	}

	@Test
	void riteWorksAfterRandomWandering(){
		ArcaneLab.completeQuest();
		for (ArcaneLab.Dir d : new ArcaneLab.Dir[]{U, U, L, D, R, R, L}) ArcaneLab.push(d);
		assertTrue(walkRite());
		assertTrue(ArcaneLab.enabled());
	}

	@Test
	void aWrongStepOrADiagonalBreaksTheRite(){
		ArcaneLab.completeQuest();
		for (int i = 0; i < 5; i++) ArcaneLab.push(ArcaneLab.RITE[i]);
		ArcaneLab.push(L); //wrong: should be D
		for (int i = 6; i < ArcaneLab.RITE.length; i++) assertFalse(ArcaneLab.push(ArcaneLab.RITE[i]));
		assertFalse(ArcaneLab.enabled());

		int w = 32;
		int c = 10 * w + 10;
		for (int i = 0; i < 9; i++) ArcaneLab.push(ArcaneLab.RITE[i]);
		ArcaneLab.onHeroStep(c, c + w + 1, w); //diagonal step
		assertFalse(ArcaneLab.push(R));
		assertFalse(ArcaneLab.enabled());
	}

	@Test
	void stepsAreReadAsTheRightDirections(){
		ArcaneLab.completeQuest();
		int w = 40, c = 20 * w + 20;
		int[][] steps = {{-1,0},{1,0},{-1,0},{1,0},{0,-1},{0,1},{-1,0},{1,0},{-1,0},{1,0}};
		boolean done = false;
		for (int[] s : steps){
			int next = c + s[0] + s[1] * w;
			done = ArcaneLab.onHeroStep(c, next, w);
			c = next;
		}
		assertTrue(done);
		assertTrue(ArcaneLab.enabled());
	}

	@Test
	void questStaysDoneAcrossRuns(){
		ArcaneLab.completeQuest();
		HeadlessGame.newRun(HeroClass.WARRIOR, 1);
		HeadlessGame.newRun(HeroClass.CLERIC, 2);
		assertTrue(ArcaneLab.questDone());
	}

	private static ScribeOfTheRat scribeOn(Level level){
		for (Mob m : level.mobs) if (m instanceof ScribeOfTheRat) return (ScribeOfTheRat) m;
		return null;
	}

	@ParameterizedTest
	@ValueSource(ints = {5, 10, 15, 20, 25})
	void scribeWaitsOnEveryBossFloor(int depth){
		HeadlessGame.newRun(HeroClass.ROGUE, 777);
		Dungeon.depth = depth;
		Level level = Dungeon.newLevel();
		ScribeOfTheRat scribe = scribeOn(level);
		assertNotNull(scribe, "no scribe on boss floor " + depth);
		assertTrue(level.passable[scribe.pos]);
		assertNotEquals(level.entrance(), scribe.pos);
	}

	@Test
	void scribeSometimesVisitsShopsAndNeverOrdinaryFloors(){
		int shops = 0, withScribe = 0;
		for (long seed = 1; seed <= 40; seed++){
			HeadlessGame.newRun(HeroClass.HUNTRESS, seed);
			Dungeon.depth = 6;
			Level level = Dungeon.newLevel();
			boolean hasShop = false;
			for (Room r : ((RegularLevel) level).rooms()) if (r instanceof ShopRoom) hasShop = true;
			ScribeOfTheRat scribe = scribeOn(level);
			if (hasShop) shops++;
			if (scribe != null) {
				assertTrue(hasShop, "scribe outside a shop floor");
				withScribe++;
			}
			Dungeon.depth = 3;
			assertNull(scribeOn(Dungeon.newLevel()), "scribe on an ordinary floor");
		}
		assertTrue(shops > 0);
		assertTrue(withScribe > 0, "scribe never appeared in " + shops + " shops");
		assertTrue(withScribe < shops, "scribe appeared in every shop");
	}

	@Test
	void scribeTextIsComplete(){
		ScribeOfTheRat s = new ScribeOfTheRat();
		for (String key : new String[]{"name","desc","greet","greet_known","testimony_1","testimony_2","results","known","ask_results","leave"}){
			assertFalse(Messages.get(s, key).contains("!!!"), "missing text " + key);
		}
		assertFalse(Messages.get(ArcaneLab.class, "opened").contains("!!!"));
	}
}
