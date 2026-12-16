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

package com.shatteredpixel.shatteredpixeldungeon.arcane.ui;

import com.shatteredpixel.shatteredpixeldungeon.ui.ScrollPane;
import com.watabou.noosa.ui.Component;

import java.util.ArrayList;

//Arcane Lab: scrolling list of LabRows. Taps are routed to the row (and chip) under the finger.
public class LabList extends ScrollPane {

	private final ArrayList<LabRow> rows = new ArrayList<>();

	public LabList(){
		super(new Component());
	}

	public LabRow add( LabRow row ){
		row.alt(rows.size() % 2 == 1);
		content.add(row);
		rows.add(row);
		return row;
	}

	public void clearRows(){
		for (LabRow r : rows) { content.remove(r); r.destroy(); }
		rows.clear();
		scrollTo(0, 0);
	}

	public void relayout(){
		layout();
	}

	@Override
	protected void layout() {
		super.layout();
		float pos = 0;
		for (LabRow r : rows){
			float h = r.preferredHeight(width);
			r.setRect(0, pos, width, h);
			pos += h;
		}
		content.setSize(width, pos);
	}

	@Override
	public void onClick( float x, float y ) {
		for (LabRow r : new ArrayList<>(rows)){
			if (r.click(x, y)) break;
		}
	}
}
