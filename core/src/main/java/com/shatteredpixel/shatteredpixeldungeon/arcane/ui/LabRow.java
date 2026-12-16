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

import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.Image;
import com.watabou.noosa.audio.Sample;
import com.watabou.noosa.ui.Component;
import com.shatteredpixel.shatteredpixeldungeon.Assets;

import java.util.ArrayList;

//Arcane Lab: one line of a lab list. Text on the left, tappable action chips on the right,
//optional weight bar behind the text. Built for fingers: chips are at least 14px tall.
public class LabRow extends Component {

	public static final int VIOLET      = 0xFF7A4FD0;
	public static final int VIOLET_DARK = 0xFF2A1B45;
	public static final int SLATE       = 0xFF1E1B26;
	public static final int SLATE_ALT   = 0xFF24202E;
	public static final int TEAL        = 0xFF7FFFD4;

	public interface Listener { void onAction( int index ); }

	protected ColorBlock bg, bar, line;
	protected Image icon;
	protected RenderedTextBlock label;
	protected final ArrayList<Chip> chips = new ArrayList<>();
	protected float barFraction = -1;
	protected Listener listener;
	protected Runnable onTapBody;
	protected boolean title;

	public LabRow( String text ){
		this(null, text);
	}

	public LabRow( Image icon, String text, String... actions ){
		super();
		if (icon != null) { this.icon = icon; add(icon); }
		label.text(text);
		for (String a : actions) addChip(a);
	}

	public static LabRow title( String text ){
		LabRow r = new LabRow(null, text);
		r.title = true;
		r.label.hardlight(TEAL);
		r.bg.color(VIOLET_DARK);
		return r;
	}

	public LabRow addChip( String text ){
		Chip c = new Chip(text);
		chips.add(c);
		add(c);
		return this;
	}

	public LabRow chipSelected( int index, boolean selected ){
		if (index >= 0 && index < chips.size()) chips.get(index).selected(selected);
		return this;
	}

	public LabRow listener( Listener l ){ listener = l; return this; }
	public LabRow onTap( Runnable r ){ onTapBody = r; return this; }
	public LabRow bar( float fraction ){ barFraction = fraction; return this; }
	public LabRow alt( boolean alt ){ if (!title) bg.color(alt ? SLATE_ALT : SLATE); return this; }
	public LabRow color( int c ){ label.hardlight(c); return this; }

	@Override
	protected void createChildren() {
		bg = new ColorBlock(1, 1, SLATE);
		add(bg);
		bar = new ColorBlock(1, 1, 0x553A2470);
		add(bar);
		line = new ColorBlock(1, 1, 0xFF120F18);
		add(line);
		label = PixelScene.renderTextBlock(6);
		add(label);
	}

	public float preferredHeight( float w ){
		width = w;
		layoutLabel();
		return Math.max(title ? 13 : 16, label.height() + 6);
	}

	private float chipsWidth(){
		float cw = 0;
		for (Chip c : chips) cw += c.prefWidth() + 2;
		return cw;
	}

	private void layoutLabel(){
		float left = 3 + (icon != null ? 19 : 0);
		int max = (int)Math.max(20, width - left - chipsWidth() - 3);
		label.maxWidth(max);
	}

	@Override
	protected void layout() {
		bg.size(width, height);
		bg.x = x; bg.y = y;
		line.size(width, 1);
		line.x = x; line.y = y + height - 1;
		layoutLabel();
		float left = x + 3;
		if (icon != null){
			icon.x = left + (16 - icon.width())/2f;
			icon.y = y + (height - icon.height())/2f;
			PixelScene.align(icon);
			left += 19;
		}
		label.setPos(left, y + (height - label.height())/2f);
		PixelScene.align(label);

		if (barFraction >= 0){
			bar.visible = true;
			bar.size(Math.max(1, (width - 2) * Math.min(1f, barFraction)), height - 3);
			bar.x = x + 1; bar.y = y + 1;
		} else {
			bar.visible = false;
		}

		float cx = x + width - 2;
		for (int i = chips.size()-1; i >= 0; i--){
			Chip c = chips.get(i);
			float cw = c.prefWidth();
			c.setRect(cx - cw, y + (height - 13)/2f, cw, 13);
			cx -= cw + 2;
		}
	}

	//coordinates are in the list's content space
	public boolean click( float px, float py ){
		if (!inside(px, py)) return false;
		for (int i = 0; i < chips.size(); i++){
			Chip c = chips.get(i);
			if (px >= c.left() - 1 && px <= c.right() + 1){
				Sample.INSTANCE.play(Assets.Sounds.CLICK);
				c.flash();
				if (listener != null) listener.onAction(i);
				return true;
			}
		}
		if (onTapBody != null){
			Sample.INSTANCE.play(Assets.Sounds.CLICK);
			onTapBody.run();
			return true;
		}
		return false;
	}

	//small flat button with a violet border; glows when selected or tapped
	public static class Chip extends Component {
		ColorBlock border, fill;
		RenderedTextBlock text;
		boolean selected;
		float glow = 0;

		Chip( String t ){
			super();
			text.text(t);
		}

		@Override
		protected void createChildren() {
			border = new ColorBlock(1, 1, VIOLET);
			add(border);
			fill = new ColorBlock(1, 1, 0xFF15121C);
			add(fill);
			text = PixelScene.renderTextBlock(6);
			add(text);
		}

		float prefWidth(){ return Math.max(14, text.width() + 8); }

		void selected( boolean s ){
			selected = s;
			fill.color(s ? 0xFF4A2E85 : 0xFF15121C);
			text.hardlight(s ? 0xFFFFFF : 0xD8C8FF);
		}

		void flash(){ glow = 1f; }

		@Override
		public void update() {
			super.update();
			if (glow > 0){
				glow -= com.watabou.noosa.Game.elapsed * 4f;
				float g = Math.max(0, glow);
				fill.color(selected ? 0xFF4A2E85 : 0xFF15121C);
				fill.am = 1; fill.ra = 0.45f*g; fill.ba = 0.8f*g; fill.ga = 0.2f*g;
			}
		}

		@Override
		protected void layout() {
			border.x = x; border.y = y; border.size(width, height);
			fill.x = x+1; fill.y = y+1; fill.size(width-2, height-2);
			text.setPos(x + (width - text.width())/2f, y + (height - text.height())/2f + 0.5f);
			PixelScene.align(text);
			if (!selected) text.hardlight(0xD8C8FF);
		}
	}
}
