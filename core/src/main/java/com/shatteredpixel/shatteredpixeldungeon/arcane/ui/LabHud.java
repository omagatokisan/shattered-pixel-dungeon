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

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.Statistics;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.arcane.ArcaneLab;
import com.shatteredpixel.shatteredpixeldungeon.arcane.ArcaneMetrics;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.ui.RenderedTextBlock;
import com.watabou.input.KeyEvent;
import com.watabou.noosa.ColorBlock;
import com.watabou.noosa.Game;
import com.watabou.noosa.Image;
import com.shatteredpixel.shatteredpixeldungeon.ui.Button;
import com.watabou.noosa.ui.Component;
import com.watabou.utils.Signal;
import com.zrp200.scrollofdebug.ScrollOfDebug;

//Arcane Lab: the eye button (opens the lab) and the live metrics overlay. Hidden unless the lab is open.
public class LabHud extends Component {

	private EyeButton eye;
	private ColorBlock metricsBg;
	private RenderedTextBlock metrics;
	private float refresh = 0;

	public float metricsX = 2, metricsY = 2;

	private final Signal.Listener<KeyEvent> keys = new Signal.Listener<KeyEvent>() {
		@Override
		public boolean onSignal( KeyEvent e ) {
			if (!e.pressed || !ArcaneLab.enabled() || !Dungeon.hero.ready) return false;
			if (e.code == Input.Keys.F8) { openLab(); return true; }
			if (e.code == Input.Keys.F9) { openConsole(); return true; }
			return false;
		}
	};

	public LabHud(){
		super();
		KeyEvent.addKeyListener(keys);
		//F8 / F9 are not key bindings (they would show up in the settings and spoil the secret)
		com.watabou.input.KeyBindings.extraKeys = k -> ArcaneLab.enabled() && (k == Input.Keys.F8 || k == Input.Keys.F9);
	}

	public static void openLab(){
		GameScene.show(new WndArcaneLab());
	}

	public static void openConsole(){
		ScrollOfDebug s = Dungeon.hero.belongings.getItem(ScrollOfDebug.class);
		if (s == null) s = new ScrollOfDebug();
		s.doRead();
	}

	@Override
	protected void createChildren() {
		eye = new EyeButton();
		add(eye);
		metricsBg = new ColorBlock(1, 1, 0xC0120F18);
		add(metricsBg);
		metrics = PixelScene.renderTextBlock(6);
		add(metrics);
	}

	@Override
	protected void layout() {
		eye.setRect(x, y, 20, 20);
	}

	@Override
	public void update() {
		boolean on = ArcaneLab.enabled();
		eye.visible = eye.active = on;
		boolean m = on && ArcaneLab.metrics();
		metrics.visible = metricsBg.visible = m;
		if (m && (refresh -= Game.elapsed) <= 0){
			refresh = 0.25f;
			int mobs = 0;
			for (Object o : Dungeon.level.mobs) mobs++;
			metrics.text(
					"_FPS_ " + Gdx.graphics.getFramesPerSecond() + "   _Turn_ " + (int) Actor.now() + "   _Floor_ " + Dungeon.depth
							+ (Dungeon.cycle > 0 ? " c" + Dungeon.cycle : "") + "\n"
					+ "_HP_ " + Dungeon.hero.HP + "/" + Dungeon.hero.HT + "   _Shield_ " + Dungeon.hero.shielding() + "\n"
					+ "_Dealt_ " + ArcaneMetrics.dealtTurn + " now, " + ArcaneMetrics.dealtTotal + " total, max " + ArcaneMetrics.biggestHit + "\n"
					+ "_Taken_ " + ArcaneMetrics.takenTurn + " now, " + ArcaneMetrics.takenTotal + " total\n"
					+ "_Kills_ " + Statistics.enemiesSlain + "   _Mobs here_ " + mobs + "   _Items rolled_ " + ArcaneMetrics.itemsRolled,
					140);
			metrics.setPos(metricsX + 3, metricsY + 3);
			metricsBg.x = metricsX; metricsBg.y = metricsY;
			metricsBg.size(metrics.width() + 6, metrics.height() + 6);
			PixelScene.align(metrics);
		}
		super.update();
	}

	@Override
	public void destroy() {
		KeyEvent.removeKeyListener(keys);
		super.destroy();
	}

	private static class EyeButton extends Button {
		private ColorBlock border, fill;
		private Image icon;
		private float pulse = 0;

		@Override
		protected void createChildren() {
			super.createChildren();
			border = new ColorBlock(1, 1, 0xFF7A4FD0);
			add(border);
			fill = new ColorBlock(1, 1, 0xE01E1B26);
			add(fill);
			icon = new Image(Assets.Interfaces.ARCANE_EYE);
			add(icon);
		}

		@Override
		protected void layout() {
			super.layout();
			border.x = x; border.y = y; border.size(width, height);
			fill.x = x + 1; fill.y = y + 1; fill.size(width - 2, height - 2);
			icon.x = x + (width - icon.width()) / 2f;
			icon.y = y + (height - icon.height()) / 2f;
			PixelScene.align(icon);
		}

		@Override
		public void update() {
			super.update();
			pulse += Game.elapsed;
			float g = 0.5f + 0.5f * (float) Math.sin(pulse * 2.2f);
			border.alpha(0.55f + 0.45f * g);
		}

		@Override
		protected void onClick() {
			super.onClick();
			if (Dungeon.hero.ready) openLab();
		}

		@Override
		protected String hoverText() {
			return "Arcane Lab (F8)";
		}
	}
}
