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

//Arcane Lab: running counters shown by the metrics overlay
public class ArcaneMetrics {

	public static long dealtTotal, takenTotal, dealtTurn, takenTurn, lastHit, biggestHit;
	public static long itemsRolled;
	public static int hitsLanded;
	private static float turnMark = -1;

	public static void reset(){
		dealtTotal = takenTotal = dealtTurn = takenTurn = lastHit = biggestHit = itemsRolled = 0;
		hitsLanded = 0;
	}

	public static void onDamage( boolean toHero, boolean byHero, long dmg, float now ){
		if (dmg <= 0) return;
		if (turnMark != (int)now){ turnMark = (int)now; dealtTurn = 0; takenTurn = 0; }
		if (toHero) { takenTotal += dmg; takenTurn += dmg; }
		else if (byHero) {
			dealtTotal += dmg; dealtTurn += dmg; lastHit = dmg; hitsLanded++;
			biggestHit = Math.max(biggestHit, dmg);
		}
	}

	public static void onItemRolled(){ itemsRolled++; }
}
