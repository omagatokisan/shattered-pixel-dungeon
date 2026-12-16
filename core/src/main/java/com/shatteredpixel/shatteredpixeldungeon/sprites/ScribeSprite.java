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

package com.shatteredpixel.shatteredpixeldungeon.sprites;

import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.watabou.noosa.TextureFilm;

//Arcane: the Scribe of THE RAT, hooded chronicler of the great cult of the Rat King
public class ScribeSprite extends MobSprite {

	public ScribeSprite() {
		super();

		texture( Assets.Sprites.SCRIBE );

		TextureFilm frames = new TextureFilm( texture, 16, 17 );

		//eyes blink, runes on the robe pulse
		idle = new Animation( 3, true );
		idle.frames( frames, 0, 0, 2, 0, 0, 1, 3, 2 );

		run = new Animation( 6, true );
		run.frames( frames, 0, 2 );

		attack = new Animation( 10, false );
		attack.frames( frames, 0 );

		die = new Animation( 10, false );
		die.frames( frames, 0 );

		play( idle );
	}

	@Override
	public int blood() {
		return 0xFF6633AA;
	}
}
