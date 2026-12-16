/*
 * Pixel Dungeon
 * Copyright (C) 2012-2015 Oleg Dolya
 *
 * Shattered Pixel Dungeon
 * Copyright (C) 2014-2024 Evan Debenham
 *
 * Experienced Pixel Dungeon
 * Copyright (C) 2019-2024 Trashbox Bobylev
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>
 */

package com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.Buff;
import com.shatteredpixel.shatteredpixeldungeon.arcane.ArcaneLab;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.RegularLevel;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.Room;
import com.shatteredpixel.shatteredpixeldungeon.levels.rooms.special.ShopRoom;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.sprites.ScribeSprite;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndOptions;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndQuest;
import com.watabou.noosa.Game;
import com.watabou.utils.Bundle;
import com.watabou.utils.PathFinder;
import com.watabou.utils.Point;
import com.watabou.utils.Random;

import java.util.ArrayList;

//Arcane: the Scribe of THE RAT. Appears on every boss floor, and sometimes in shops.
//He keeps the hidden quest whose reward is knowledge of the Rite (which unlocks the Arcane Lab).
//The quest itself is a placeholder for now: hearing the Scribe's full testimony completes it.
public class ScribeOfTheRat extends NPC {

	public static final float SHOP_CHANCE = 0.35f;

	{
		spriteClass = ScribeSprite.class;
		properties.add(Property.IMMOVABLE);
	}

	private boolean seenBefore = false;

	@Override
	protected boolean act() {
		if (!seenBefore && Dungeon.level.heroFOV[pos]) {
			yell(Messages.get(this, ArcaneLab.questDone() ? "greet_known" : "greet"));
			seenBefore = true;
		}
		return super.act();
	}

	@Override
	public int defenseSkill( Char enemy ) {
		return INFINITE_EVASION;
	}

	@Override
	public void damage( long dmg, Object src ) {
		//the chronicler cannot be harmed
	}

	@Override
	public boolean add( Buff buff ) {
		return false;
	}

	@Override
	public boolean reset() {
		return true;
	}

	@Override
	protected Char chooseEnemy() {
		return null;
	}

	@Override
	public boolean interact( Char c ) {
		sprite.turnTo( pos, Dungeon.hero.pos );
		if (c != Dungeon.hero) return true;

		if (!ArcaneLab.questDone()) {
			//placeholder quest: the full testimony is the quest, and the "results" are given at its end
			Game.runOnRenderThread(() -> GameScene.show(new WndQuest(this,
					Messages.get(ScribeOfTheRat.this, "testimony_1") + "\n\n" + Messages.get(ScribeOfTheRat.this, "testimony_2")) {
				@Override
				public void hide() {
					super.hide();
					ArcaneLab.completeQuest();
					GameScene.show(new WndQuest(ScribeOfTheRat.this, Messages.get(ScribeOfTheRat.this, "results")));
				}
			}));
		} else {
			Game.runOnRenderThread(() -> GameScene.show(new WndOptions(sprite(),
					Messages.titleCase(name()),
					Messages.get(ScribeOfTheRat.this, "known"),
					Messages.get(ScribeOfTheRat.this, "ask_results"),
					Messages.get(ScribeOfTheRat.this, "leave")) {
				@Override
				protected void onSelect( int index ) {
					if (index == 0) {
						GameScene.show(new WndQuest(ScribeOfTheRat.this, Messages.get(ScribeOfTheRat.this, "results")));
					}
				}
			}));
		}
		return true;
	}

	private static final String SEEN = "seen";

	@Override
	public void storeInBundle( Bundle bundle ) {
		super.storeInBundle(bundle);
		bundle.put(SEEN, seenBefore);
	}

	@Override
	public void restoreFromBundle( Bundle bundle ) {
		super.restoreFromBundle(bundle);
		seenBefore = bundle.getBoolean(SEEN);
	}

	//called after a new level is created
	public static void trySpawn( Level level, boolean bossFloor ){
		int cell = -1;
		if (bossFloor) {
			cell = cellNear(level, level.entrance());
		} else if (level instanceof RegularLevel && Random.Float() < SHOP_CHANCE) {
			for (Room r : ((RegularLevel) level).rooms()) {
				if (r instanceof ShopRoom) {
					ArrayList<Integer> options = new ArrayList<>();
					for (Point p : r.getPoints()) {
						int c = level.pointToCell(p);
						if (r.inside(p) && validCell(level, c)) options.add(c);
					}
					if (!options.isEmpty()) cell = Random.element(options);
					break;
				}
			}
		}
		if (cell != -1) {
			ScribeOfTheRat scribe = new ScribeOfTheRat();
			scribe.pos = cell;
			level.mobs.add(scribe);
		}
	}

	private static boolean validCell( Level level, int c ){
		return c >= 0 && c < level.length() && level.passable[c] && !level.solid[c]
				&& c != level.entrance() && c != level.exit()
				&& level.findMob(c) == null && level.heaps.get(c) == null;
	}

	//closest free cell 2+ tiles away from the given cell (keeps the stairs clear)
	private static int cellNear( Level level, int from ){
		if (from < 0) return -1;
		PathFinder.buildDistanceMap(from, level.passable);
		int best = -1, bestDist = Integer.MAX_VALUE;
		for (int c = 0; c < level.length(); c++){
			int d = PathFinder.distance[c];
			if (d >= 2 && d < bestDist && validCell(level, c)){
				best = c; bestDist = d;
			}
		}
		return best;
	}
}
