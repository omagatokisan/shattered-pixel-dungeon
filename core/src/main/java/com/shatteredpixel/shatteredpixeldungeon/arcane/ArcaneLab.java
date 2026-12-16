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

package com.shatteredpixel.shatteredpixeldungeon.arcane;

import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.ShatteredPixelDungeon;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;
import com.watabou.noosa.audio.Sample;
import com.shatteredpixel.shatteredpixeldungeon.Assets;

import java.util.ArrayList;

//Arcane: global (all heroes, all runs) state of the hidden Arcane Lab developer tools.
//  - the Scribe of THE RAT quest must be completed once (stored in game settings, never resets)
//  - then walking the Rite of the Swaying Rat toggles the lab on and off, anywhere
public class ArcaneLab {

	public static final String KEY_QUEST_DONE = "arcane_scribe_quest_done";
	public static final String KEY_LAB_ON     = "arcane_lab_enabled";

	//Directions: L, R, U, D (single deliberate steps)
	public enum Dir { L, R, U, D }

	//the rite: west, east, west, east, up, down, west, east, west, east
	public static final Dir[] RITE = { Dir.L, Dir.R, Dir.L, Dir.R, Dir.U, Dir.D, Dir.L, Dir.R, Dir.L, Dir.R };

	private static final ArrayList<Dir> recent = new ArrayList<>();

	public static boolean questDone(){
		return SPDSettings.getBoolean(KEY_QUEST_DONE, false);
	}

	public static void completeQuest(){
		SPDSettings.put(KEY_QUEST_DONE, true);
	}

	public static boolean enabled(){
		return questDone() && SPDSettings.getBoolean(KEY_LAB_ON, false);
	}

	public static void setEnabled( boolean on ){
		SPDSettings.put(KEY_LAB_ON, on);
		for (Runnable r : listeners) r.run();
	}

	// ---------- lab switches (only active while the lab is open) ----------
	public static final String KEY_GOD      = "arcane_lab_god";
	public static final String KEY_NOHUNGER = "arcane_lab_nohunger";
	public static final String KEY_ONEHIT   = "arcane_lab_onehit";
	public static final String KEY_METRICS  = "arcane_lab_metrics";

	public static boolean flag( String key ){ return enabled() && SPDSettings.getBoolean(key, false); }
	public static void setFlag( String key, boolean on ){ SPDSettings.put(key, on); for (Runnable r : listeners) r.run(); }
	public static boolean god(){ return flag(KEY_GOD); }
	public static boolean noHunger(){ return flag(KEY_NOHUNGER); }
	public static boolean oneHit(){ return flag(KEY_ONEHIT); }
	public static boolean metrics(){ return flag(KEY_METRICS); }

	public static void resetQuestForTesting(){
		SPDSettings.put(KEY_QUEST_DONE, false);
		SPDSettings.put(KEY_LAB_ON, false);
		for (Runnable r : listeners) r.run();
	}

	private static final ArrayList<Runnable> listeners = new ArrayList<>();
	public static void addListener( Runnable r ){ listeners.add(r); }
	public static void removeListener( Runnable r ){ listeners.remove(r); }

	public static void resetRite(){
		recent.clear();
	}

	//called whenever the hero completes a deliberate single-tile step (keyboard or tap on adjacent tile)
	//returns true if the rite was completed by this step
	public static boolean onHeroStep( int from, int to, int width ){
		int dx = (to % width) - (from % width);
		int dy = (to / width) - (from / width);
		Dir d;
		if (dy == 0 && dx == -1)      d = Dir.L;
		else if (dy == 0 && dx == 1)  d = Dir.R;
		else if (dx == 0 && dy == -1) d = Dir.U;
		else if (dx == 0 && dy == 1)  d = Dir.D;
		else { recent.clear(); return false; } //diagonals break the rite

		return push(d);
	}

	//separated from movement so it can be unit tested
	public static boolean push( Dir d ){
		recent.add(d);
		while (recent.size() > RITE.length) recent.remove(0);
		if (recent.size() < RITE.length) return false;
		for (int i = 0; i < RITE.length; i++){
			if (recent.get(i) != RITE[i]) return false;
		}
		recent.clear();
		if (!questDone()) return false; //the rite means nothing to the uninitiated

		setEnabled(!enabled());
		if (Dungeon.hero != null && com.watabou.noosa.Game.instance != null && ShatteredPixelDungeon.scene() instanceof GameScene) {
			GLog.p(Messages.get(ArcaneLab.class, enabled() ? "opened" : "closed"));
			GameScene.flash(0x6633AA);
			Sample.INSTANCE.play(Assets.Sounds.TELEPORT);
		}
		return true;
	}
}
