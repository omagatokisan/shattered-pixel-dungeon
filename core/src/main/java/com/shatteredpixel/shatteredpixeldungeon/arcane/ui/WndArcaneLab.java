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

import com.shatteredpixel.shatteredpixeldungeon.Assets;
import com.shatteredpixel.shatteredpixeldungeon.Challenges;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.actors.Actor;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.buffs.*;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.Hero;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.npcs.ScribeOfTheRat;
import com.shatteredpixel.shatteredpixeldungeon.arcane.ArcaneBalance;
import com.shatteredpixel.shatteredpixeldungeon.arcane.ArcaneBalance.Data;
import com.shatteredpixel.shatteredpixeldungeon.arcane.ArcaneBalance.Layer;
import com.shatteredpixel.shatteredpixeldungeon.arcane.ArcaneLab;
import com.shatteredpixel.shatteredpixeldungeon.arcane.ArcaneMetrics;
import com.shatteredpixel.shatteredpixeldungeon.effects.Speck;
import com.shatteredpixel.shatteredpixeldungeon.items.Generator;
import com.shatteredpixel.shatteredpixeldungeon.items.Item;
import com.shatteredpixel.shatteredpixeldungeon.items.scrolls.ScrollOfTeleportation;
import com.shatteredpixel.shatteredpixeldungeon.journal.Bestiary;
import com.shatteredpixel.shatteredpixeldungeon.journal.Catalog;
import com.shatteredpixel.shatteredpixeldungeon.levels.Level;
import com.shatteredpixel.shatteredpixeldungeon.levels.Terrain;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.shatteredpixel.shatteredpixeldungeon.scenes.CellSelector;
import com.shatteredpixel.shatteredpixeldungeon.scenes.GameScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.InterlevelScene;
import com.shatteredpixel.shatteredpixeldungeon.scenes.PixelScene;
import com.shatteredpixel.shatteredpixeldungeon.sprites.ItemSprite;
import com.shatteredpixel.shatteredpixeldungeon.ui.Icons;
import com.shatteredpixel.shatteredpixeldungeon.utils.GLog;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndMessage;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndTabbed;
import com.shatteredpixel.shatteredpixeldungeon.windows.WndTextInput;
import com.watabou.noosa.Game;
import com.watabou.noosa.Image;
import com.watabou.noosa.audio.Sample;
import com.watabou.utils.PathFinder;
import com.watabou.utils.Reflection;
import com.zrp200.scrollofdebug.ScrollOfDebug;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.function.Consumer;

//Arcane Lab: the developer and tester tool window. Same window on phone and PC.
public class WndArcaneLab extends WndTabbed {

	//remembered between openings
	private static int lastTab = 0;
	private static Layer editLayer = Layer.LIVE;
	private static boolean spawnAlly = false;
	private static boolean spawnAtTile = false;
	private static int spawnCount = 1;

	private final LabList[] pages = new LabList[7];
	private final int W, H;

	public WndArcaneLab(){
		super();

		//fit inside the safe area (notch, punch hole, home bar) with room for the tabs and the frame
		com.watabou.utils.RectF safe = Game.platform.getSafeInsets(com.watabou.utils.PlatformSupport.INSET_ALL);
		float zoom = PixelScene.defaultZoom;
		float safeW = (Game.width - safe.left - safe.right) / zoom;
		float safeH = (Game.height - safe.top - safe.bottom) / zoom;
		W = (int)Math.min(safeW - 12, PixelScene.landscape() ? 280 : 200);
		H = (int)Math.min(safeH - tabHeight() - 18, 320);
		resize(W, H);

		Image[] icons = {
				Icons.get(Icons.STAIRS), Icons.get(Icons.PLUS), Icons.get(Icons.SKULL),
				Icons.get(Icons.CHEESY_CHEEST), Icons.get(Icons.TALENT),
				Icons.get(Icons.DEPTH), Icons.get(Icons.DATA)
		};
		for (int i = 0; i < pages.length; i++){
			final int idx = i;
			pages[i] = new LabList();
			add(pages[i]);
			pages[i].setRect(0, 0, W, H);
			pages[i].visible = pages[i].active = false;
			add(new IconTab(icons[i]){
				@Override
				protected void select( boolean value ) {
					super.select(value);
					pages[idx].visible = pages[idx].active = value;
					if (value) { lastTab = idx; build(idx); }
				}
			});
		}
		layoutTabs();
		select(Math.min(lastTab, pages.length - 1));
	}

	private void build( int tab ){
		switch (tab){
			case 0: teleport(); break;
			case 1: spawn(); break;
			case 2: monsters(); break;
			case 3: drops(); break;
			case 4: player(); break;
			case 5: world(); break;
			case 6: data(); break;
		}
	}

	private LabList page(){ return pages[lastTab]; }

	private LabList start( String title ){
		LabList p = page();
		p.clearRows();
		p.add(LabRow.title(title));
		return p;
	}

	private void done(){ page().relayout(); }

	private void rebuild(){ build(lastTab); }

	private static String n( double v ){
		if (Math.abs(v - Math.round(v)) < 0.005) return String.valueOf(Math.round(v));
		return String.format(Locale.ENGLISH, "%.2f", v);
	}

	private void ask( String title, String initial, Consumer<String> then ){
		GameScene.show(new WndTextInput(title, null, initial, 64, false, "OK", "Cancel"){
			@Override
			public void onSelect( boolean positive, String text ) {
				if (positive && !text.trim().isEmpty()) then.accept(text.trim());
			}
		});
	}

	private static void info( String title, String text ){
		GameScene.show(new WndMessage("_" + title + "_\n\n" + text));
	}

	private void pickCell( String prompt, Consumer<Integer> then ){
		hide();
		GameScene.selectCell(new CellSelector.Listener(){
			@Override
			public void onSelect( Integer cell ) {
				if (cell != null && cell >= 0 && cell < Dungeon.level.length()) then.accept(cell);
				GameScene.show(new WndArcaneLab());
			}
			@Override
			public String prompt() { return prompt; }
		});
	}

	// =================== TELEPORT ===================

	private void teleport(){
		LabList p = start("Teleport  -  you are on floor " + Dungeon.depth + (Dungeon.branch != 0 ? " (branch " + Dungeon.branch + ")" : ""));
		p.add(new LabRow(null, "Pick any tile on this floor", "Pick")).listener(i ->
				pickCell("Teleport to which tile?", cell -> {
					if (Dungeon.level.passable[cell] && Actor.findChar(cell) == null) {
						ScrollOfTeleportation.appear(Dungeon.hero, cell);
						Dungeon.level.occupyCell(Dungeon.hero);
						Dungeon.observe();
						GameScene.updateFog();
					} else GLog.w("That tile is blocked.");
				}));
		p.add(new LabRow(null, "Stairs on this floor", "Up", "Down")).listener(i -> {
			int cell = i == 0 ? Dungeon.level.entrance() : Dungeon.level.exit();
			if (cell >= 0) jumpNear(cell);
		});
		for (Mob m : Dungeon.level.mobs){
			if (m instanceof ScribeOfTheRat){
				p.add(new LabRow(null, "The Scribe of THE RAT", "Go")).listener(i -> jumpNear(m.pos));
			}
			if (m.properties().contains(Char.Property.BOSS) && m.isAlive()){
				p.add(new LabRow(null, "Boss: " + Messages.titleCase(m.name()), "Go")).listener(i -> jumpNear(m.pos));
			}
		}
		p.add(LabRow.title("Floors"));
		String[] regions = {"Sewers", "Prison", "Caves", "Dwarven City", "Demon Halls"};
		for (int d = 1; d <= 26; d++){
			final int depth = d;
			String region = d <= 25 ? regions[(d-1)/5] : "Amulet";
			boolean boss = Dungeon.bossLevel(d);
			boolean shop = d == 6 || d == 11 || d == 16 || d == 21;
			String text = "Floor " + d + "  " + region + (boss ? "  _boss_" : "") + (shop ? "  shop" : "")
					+ (d == Dungeon.depth && Dungeon.branch == 0 ? "  (here)" : "");
			p.add(new LabRow(null, text, "Go")).listener(i -> travel(depth, 0));
		}
		p.add(LabRow.title("Special areas (experimental)"));
		p.add(new LabRow(null, "Quest mine, floors 11-14 (Blacksmith quest)", "11", "12", "13", "14"))
				.listener(i -> travel(11 + i, 1));
		done();
	}

	private void jumpNear( int cell ){
		int best = -1;
		PathFinder.buildDistanceMap(cell, Dungeon.level.passable);
		int bestD = Integer.MAX_VALUE;
		for (int c = 0; c < Dungeon.level.length(); c++){
			int d = PathFinder.distance[c];
			if (d < bestD && d >= 1 && Dungeon.level.passable[c] && Actor.findChar(c) == null){ best = c; bestD = d; }
		}
		if (best == -1) return;
		hide();
		ScrollOfTeleportation.appear(Dungeon.hero, best);
		Dungeon.level.occupyCell(Dungeon.hero);
		Dungeon.observe();
		GameScene.updateFog();
	}

	private void travel( int depth, int branch ){
		hide();
		Level.beforeTransition();
		Invisibility.dispel();
		InterlevelScene.mode = InterlevelScene.Mode.RETURN;
		InterlevelScene.returnDepth = depth;
		InterlevelScene.returnBranch = branch;
		InterlevelScene.returnPos = -1;
		Game.switchScene(InterlevelScene.class);
	}

	// =================== SPAWN / DESPAWN ===================

	private String filter = "";

	private void spawn(){
		LabList p = start("Spawn and despawn");
		p.add(new LabRow(null, "Side", "Enemy", "Ally")).listener(i -> { spawnAlly = i == 1; rebuild(); })
				.chipSelected(spawnAlly ? 1 : 0, true);
		p.add(new LabRow(null, "Place", "Near me", "Pick tile")).listener(i -> { spawnAtTile = i == 1; rebuild(); })
				.chipSelected(spawnAtTile ? 1 : 0, true);
		p.add(new LabRow(null, "How many", "1", "3", "5", "10")).listener(i -> { spawnCount = new int[]{1,3,5,10}[i]; rebuild(); })
				.chipSelected(spawnCount == 1 ? 0 : spawnCount == 3 ? 1 : spawnCount == 5 ? 2 : 3, true);
		p.add(new LabRow(null, "Search: " + (filter.isEmpty() ? "(everything)" : "_" + filter + "_"), "Search", "Clear"))
				.listener(i -> { if (i == 0) ask("Search monsters", filter, t -> { filter = t; rebuild(); }); else { filter = ""; rebuild(); } });

		if (!filter.isEmpty()) spawnCatalog(p);
		p.add(LabRow.title("On this floor"));
		int count = 0;
		for (Mob m : new ArrayList<>(Dungeon.level.mobs)){
			if (!m.isAlive()) continue;
			count++;
			String side = m.alignment == Char.Alignment.ALLY ? "ally" : m.alignment == Char.Alignment.NEUTRAL ? "neutral" : "enemy";
			p.add(new LabRow(null, Messages.titleCase(m.name()) + "  _" + m.HP + "/" + m.HT + "_  " + side, "Kill", "Remove")).listener(i -> {
				if (i == 0) m.die(null);
				else { m.destroy(); if (m.sprite != null) m.sprite.killAndErase(); }
				rebuild();
			});
		}
		if (count > 0){
			p.add(new LabRow(null, "All enemies on this floor", "Kill all", "Remove all")).listener(i -> {
				for (Mob m : new ArrayList<>(Dungeon.level.mobs)){
					if (m.alignment != Char.Alignment.ENEMY) continue;
					if (i == 0) m.die(null);
					else { m.destroy(); if (m.sprite != null) m.sprite.killAndErase(); }
				}
				rebuild();
			});
		} else p.add(new LabRow("No monsters here."));

		if (filter.isEmpty()) spawnCatalog(p);
		done();
	}

	private void spawnCatalog( LabList p ){
		for (Bestiary b : Bestiary.values()){
			if (b == Bestiary.TRAP || b == Bestiary.PLANT) continue;
			ArrayList<Class<?>> list = new ArrayList<>();
			for (Class<?> c : b.entities()){
				if (!Mob.class.isAssignableFrom(c)) continue;
				if (!filter.isEmpty() && !c.getSimpleName().toLowerCase(Locale.ENGLISH).contains(filter.toLowerCase(Locale.ENGLISH))
						&& !mobName(c).toLowerCase(Locale.ENGLISH).contains(filter.toLowerCase(Locale.ENGLISH))) continue;
				list.add(c);
			}
			if (list.isEmpty()) continue;
			p.add(LabRow.title(bestiaryName(b)));
			for (Class<?> c : list){
				p.add(new LabRow(null, mobName(c), "Spawn")).listener(i -> doSpawn(c));
			}
		}
	}

	private static String bestiaryName( Bestiary b ){
		switch (b){
			case BOSSES: return "Bosses";
			case NEUTRAL: return "Neutral characters";
			case ALLY: return "Allies";
			default:
				String s = b.name().toLowerCase(Locale.ENGLISH);
				return Character.toUpperCase(s.charAt(0)) + s.substring(1) + " monsters";
		}
	}

	private static String mobName( Class<?> c ){
		String n = Messages.get(c, "name");
		return n.startsWith("!!!") ? c.getSimpleName() : Messages.titleCase(n);
	}

	private void doSpawn( Class<?> cls ){
		if (spawnAtTile){
			pickCell("Spawn where?", cell -> placeMobs(cls, cell));
		} else {
			placeMobs(cls, Dungeon.hero.pos);
		}
	}

	private void placeMobs( Class<?> cls, int around ){
		PathFinder.buildDistanceMap(around, Dungeon.level.passable);
		ArrayList<Integer> cells = new ArrayList<>();
		for (int r = 0; r < 12 && cells.size() < spawnCount; r++){
			for (int c = 0; c < Dungeon.level.length() && cells.size() < spawnCount; c++){
				if (PathFinder.distance[c] == r && Dungeon.level.passable[c] && Actor.findChar(c) == null
						&& !Dungeon.level.solid[c] && c != around || (r == 0 && c == around && Actor.findChar(c) == null && Dungeon.level.passable[c])){
					if (!cells.contains(c) && Actor.findChar(c) == null) cells.add(c);
				}
			}
		}
		int made = 0;
		for (int cell : cells){
			try {
				Mob m = (Mob) Reflection.newInstanceUnhandled(cls);
				m.pos = cell;
				if (spawnAlly) {
					m.alignment = Char.Alignment.ALLY;
					m.state = m.WANDERING;
				}
				GameScene.add(m);
				Dungeon.level.occupyCell(m);
				ScrollOfTeleportation.appearVFX(m);
				made++;
			} catch (Exception e){
				GLog.w("Could not spawn " + cls.getSimpleName() + ": " + e.getClass().getSimpleName());
				Game.reportException(e);
				break;
			}
		}
		if (made > 0) GLog.p("Spawned " + made + " x " + mobName(cls) + (spawnAlly ? " (ally)" : ""));
		else GLog.w("No free space to spawn.");
		if (!spawnAtTile) rebuild();
	}

	// =================== MONSTERS / BOSSES ===================

	private Class<?> editing = null;

	private void layerRow( LabList p ){
		String preset = ArcaneBalance.presetName();
		p.add(new LabRow(null, "Save edits to", "Live", "Preset" + (preset != null ? ": " + preset : ""), "Game data"))
				.listener(i -> {
					if (i == 1 && ArcaneBalance.presetName() == null){
						ask("Name for the new preset", "", name -> {
							ArcaneBalance.savePreset(name, new Data());
							ArcaneBalance.loadPreset(name);
							editLayer = Layer.PRESET;
							rebuild();
						});
						return;
					}
					editLayer = i == 0 ? Layer.LIVE : i == 1 ? Layer.PRESET : Layer.DEVICE;
					rebuild();
				})
				.chipSelected(editLayer == Layer.LIVE ? 0 : editLayer == Layer.PRESET ? 1 : 2, true);
	}

	private static void edit( Consumer<Data> change ){
		Layer target = editLayer;
		if (target == Layer.PRESET && ArcaneBalance.presetName() == null) target = Layer.LIVE;
		Data d = ArcaneBalance.layer(target).copy();
		change.accept(d);
		switch (target){
			case DEVICE: ArcaneBalance.saveDevice(d); break;
			case PRESET:
				ArcaneBalance.savePreset(ArcaneBalance.presetName(), d);
				ArcaneBalance.setLayer(Layer.PRESET, d);
				break;
			default: ArcaneBalance.setLayer(Layer.LIVE, d);
		}
	}

	private void monsters(){
		if (editing != null){ monsterEditor(editing); return; }
		LabList p = start("Monsters and bosses");
		layerRow(p);
		p.add(new LabRow(null, "_All monsters_ (applies to every monster)", "Edit")).listener(i -> monsterEditor(null));

		p.add(LabRow.title("Bosses"));
		p.add(new LabRow(null, "Go to a boss floor", "5", "10", "15", "20", "25")).listener(i -> travel(5 * (i + 1), 0));
		for (Mob m : Dungeon.level.mobs){
			if (m.isAlive() && m.properties().contains(Char.Property.BOSS)){
				p.add(new LabRow(null, "Here: " + Messages.titleCase(m.name()) + "  _" + m.HP + "/" + m.HT + "_", "Heal", "50%", "1 HP", "Kill"))
						.listener(i -> {
							if (i == 0) m.HP = m.HT;
							else if (i == 1) m.HP = Math.max(1, m.HT / 2);
							else if (i == 2) m.HP = 1;
							else m.die(null);
							rebuild();
						});
			}
		}
		mobSection(p, Bestiary.BOSSES, false);
		for (Bestiary b : Bestiary.values()){
			if (b == Bestiary.TRAP || b == Bestiary.PLANT || b == Bestiary.BOSSES) continue;
			mobSection(p, b, true);
		}
		done();
	}

	private void mobSection( LabList p, Bestiary b, boolean withTitle ){
		if (withTitle) p.add(LabRow.title(bestiaryName(b)));
		for (Class<?> c : b.entities()){
			if (!Mob.class.isAssignableFrom(c)) continue;
			int edits = edits(c.getSimpleName());
			p.add(new LabRow(null, mobName(c) + (edits > 0 ? "  _" + edits + " edited_" : ""), "Edit"))
					.listener(i -> monsterEditor(c));
		}
	}

	private static boolean isBoss( Class<?> c ){
		return c != null && Bestiary.BOSSES.entities().contains(c);
	}

	private static int edits( String key ){
		LinkedHashMap<String, String> m = ArcaneBalance.effective().monsters.get(key);
		return m == null ? 0 : m.size();
	}

	private void monsterEditor( Class<?> cls ){
		editing = cls;
		String key = cls == null ? "*" : cls.getSimpleName();
		LabList p = start((cls == null ? "All monsters" : mobName(cls)) + "  -  stats");
		p.add(new LabRow(null, "Back to the list", "Back")).listener(i -> { editing = null; rebuild(); });
		layerRow(p);

		//live sample of the game's own numbers
		Mob sample = null;
		if (cls != null) {
			try { sample = (Mob) Reflection.newInstanceUnhandled(cls); } catch (Exception e) { sample = null; }
		}
		for (String stat : ArcaneBalance.STATS){
			String rule = ArcaneBalance.effective().monsters.containsKey(key) ? ArcaneBalance.effective().monsters.get(key).get(stat) : null;
			Layer src = ArcaneBalance.sourceOf(key, stat);
			String base = sample != null ? baseValue(sample, stat) : "-";
			String text = statName(stat) + "  game: " + base
					+ (rule != null ? "  _" + rule + "_ (" + layerName(src) + ")" : "");
			p.add(new LabRow(null, text, "x0.5", "x2", "Set", "Clear")).listener(i -> {
				try {
					if (i == 0) edit(d -> d.setStat(key, stat, "x0.5"));
					else if (i == 1) edit(d -> d.setStat(key, stat, "x2"));
					else if (i == 3) edit(d -> d.setStat(key, stat, null));
					else {
						ask(statName(stat) + ": x1.5 multiplies, =40 sets" + (stat.equals("damage") || stat.equals("armor") ? ", =5-10 sets a range" : "")
										+ (stat.equals("loot") ? " (chance 0 to 1)" : ""),
								rule != null ? rule : "", t -> {
									String err = ArcaneBalance.validate(stat, t);
									if (err != null) { info("Not saved", err); return; }
									edit(d -> d.setStat(key, stat, t));
									rebuild();
								});
						return;
					}
					rebuild();
				} catch (IllegalArgumentException e){
					info("Not saved", e.getMessage());
				}
			});
		}
		p.add(new LabRow(null, "Apply HP, XP, speed and loot to monsters already on this floor", "Apply")).listener(i -> {
			int n = 0;
			for (Mob m : Dungeon.level.mobs){
				if (cls == null || m.getClass() == cls){ ArcaneBalance.onMobSpawn(m); n++; }
			}
			GLog.p("Re-applied stats to " + n + " monsters.");
			rebuild();
		});
		p.add(new LabRow(null, "Damage, accuracy, evasion and armor apply instantly. HP, XP, speed and loot apply to new spawns."));
		done();
	}

	private static String statName( String s ){
		switch (s){
			case "hp": return "HP";
			case "exp": return "XP";
			case "loot": return "Loot chance";
			default: return Character.toUpperCase(s.charAt(0)) + s.substring(1);
		}
	}

	private static String layerName( Layer l ){
		if (l == null) return "";
		switch (l){
			case SHIPPED: return "shipped";
			case DEVICE: return "game data";
			case PRESET: return "preset";
			default: return "live";
		}
	}

	private static String baseValue( Mob m, String stat ){
		try {
			Hero h = Dungeon.hero;
			switch (stat){
				case "hp": return n(m.HT);
				case "exp": return n(m.EXP);
				case "speed": return n(m.getBaseSpeed());
				case "loot": return n(m.getBaseLootChance());
				case "accuracy": return n(m.attackSkill(h));
				case "evasion": return n(m.defenseSkill(h));
				case "damage": {
					long lo = Long.MAX_VALUE, hi = 0;
					for (int i = 0; i < 30; i++){ long d = m.damageRoll(); lo = Math.min(lo, d); hi = Math.max(hi, d); }
					return lo + "-" + hi;
				}
				case "armor": {
					long lo = Long.MAX_VALUE, hi = 0;
					for (int i = 0; i < 30; i++){ long d = m.drRoll(); lo = Math.min(lo, d); hi = Math.max(hi, d); }
					return lo + "-" + hi;
				}
			}
		} catch (Exception e){
			//some monsters need a level context for some stats
		}
		return "?";
	}

	// =================== DROPS ===================

	private Generator.Category dropCat = null;

	private void drops(){
		if (dropCat != null){ dropItems(dropCat); return; }
		LabList p = start("Drop tables");
		layerRow(p);
		Data eff = ArcaneBalance.effective();
		float total = 0, max = 0.01f;
		ArrayList<Generator.Category> weighted = new ArrayList<>();
		for (Generator.Category c : Generator.Category.values()){
			float w = catWeight(eff, c);
			if (ArcaneBalance.originalCategoryWeight(c) <= 0 && !eff.categories.containsKey(c.name())) continue;
			weighted.add(c);
			total += w; max = Math.max(max, w);
		}
		p.add(LabRow.title("How often each kind of loot drops"));
		for (Generator.Category c : weighted){
			float w = catWeight(eff, c);
			boolean changed = eff.categories.containsKey(c.name());
			String text = catName(c) + "  _" + n(w) + "_  " + (total > 0 ? n(100 * w / total) + "%" : "") + (changed ? "  (edited)" : "");
			p.add(new LabRow(null, text, "-", "+", "Set", "Reset")).bar(w / max)
					.onTap(() -> { if (c.classes != null && c.classes.length > 0) { dropCat = c; rebuild(); } })
					.listener(i -> {
						if (i == 0) edit(d -> d.categories.put(c.name(), Math.max(0, w - 1)));
						else if (i == 1) edit(d -> d.categories.put(c.name(), w + 1));
						else if (i == 3) edit(d -> d.categories.remove(c.name()));
						else { ask("Weight for " + catName(c), n(w), t -> {
							try { float f = Float.parseFloat(t); if (f < 0) throw new NumberFormatException();
								edit(d -> d.categories.put(c.name(), f)); rebuild(); }
							catch (NumberFormatException e){ info("Not saved", "Weight must be a number 0 or higher."); }
						}); return; }
						rebuild();
					});
		}
		p.add(LabRow.title("What drops inside each kind"));
		for (Generator.Category c : Generator.Category.values()){
			if (c.classes == null || c.classes.length == 0) continue;
			LinkedHashMap<String, Float> over = eff.items.get(c.name());
			String extra = c.name().startsWith("WEP_T") ? "  (melee weapons of this tier)"
					: c.name().startsWith("MIS_T") ? "  (thrown weapons of this tier)" : "";
			p.add(new LabRow(null, catName(c) + "  " + c.classes.length + " items" + extra
					+ (over != null ? "  _" + over.size() + " edited_" : ""), "Items"))
					.listener(i -> { dropCat = c; rebuild(); });
		}
		p.add(new LabRow(null, "Monster loot chance is edited per monster under Monsters (Loot chance)."));
		done();
	}

	private static String catName( Generator.Category c ){
		String s = c.name();
		if (s.startsWith("WEP_T")) return "Melee weapons tier " + s.substring(5);
		if (s.startsWith("MIS_T")) return "Thrown weapons tier " + s.substring(5);
		if (s.equals("WEAPON")) return "Melee weapons (tier picked by floor)";
		if (s.equals("MISSILE")) return "Thrown weapons (tier picked by floor)";
		s = s.toLowerCase(Locale.ENGLISH).replace('_', ' ');
		return Character.toUpperCase(s.charAt(0)) + s.substring(1);
	}

	private static float catWeight( Data eff, Generator.Category c ){
		Float w = eff.categories.get(c.name());
		return w != null ? w : ArcaneBalance.originalCategoryWeight(c);
	}


	private void dropItems( Generator.Category c ){
		LabList p = start(catName(c) + "  -  items");
		p.add(new LabRow(null, "Back to drop tables", "Back")).listener(i -> { dropCat = null; rebuild(); });
		layerRow(p);
		Data eff = ArcaneBalance.effective();
		LinkedHashMap<String, Float> over = eff.items.get(c.name());
		float total = 0, max = 0.01f;
		float[] ws = new float[c.classes.length];
		for (int i = 0; i < c.classes.length; i++){
			String k = c.classes[i].getSimpleName();
			ws[i] = over != null && over.containsKey(k) ? over.get(k) : ArcaneBalance.originalWeight(c, i);
			total += ws[i]; max = Math.max(max, ws[i]);
		}
		for (int i = 0; i < c.classes.length; i++){
			final Class<?> cls = c.classes[i];
			final String k = cls.getSimpleName();
			final float w = ws[i];
			Image icon = null;
			try { icon = new ItemSprite((Item) Reflection.newInstanceUnhandled(cls)); } catch (Exception e) { icon = null; }
			String name;
			try { name = Messages.titleCase(((Item) Reflection.newInstanceUnhandled(cls)).trueName()); } catch (Exception e) { name = k; }
			boolean changed = over != null && over.containsKey(k);
			String text = name + "  _" + n(w) + "_  " + (total > 0 ? n(100 * w / total) + "%" : "") + (changed ? "  (edited)" : "");
			p.add(new LabRow(icon, text, "-", "+", "Set", "Reset")).bar(w / max).listener(a -> {
				if (a == 0) edit(d -> d.items.computeIfAbsent(c.name(), x -> new LinkedHashMap<>()).put(k, Math.max(0, w - 1)));
				else if (a == 1) edit(d -> d.items.computeIfAbsent(c.name(), x -> new LinkedHashMap<>()).put(k, w + 1));
				else if (a == 3) edit(d -> { if (d.items.containsKey(c.name())) { d.items.get(c.name()).remove(k); if (d.items.get(c.name()).isEmpty()) d.items.remove(c.name()); } });
				else { ask("Weight for " + k, n(w), t -> {
					try { float f = Float.parseFloat(t); if (f < 0) throw new NumberFormatException();
						edit(d -> d.items.computeIfAbsent(c.name(), x -> new LinkedHashMap<>()).put(k, f)); rebuild(); }
					catch (NumberFormatException e){ info("Not saved", "Weight must be a number 0 or higher."); }
				}); return; }
				rebuild();
			});
		}
		done();
	}

	// =================== PLAYER ===================

	private void player(){
		Hero h = Dungeon.hero;
		LabList p = start("Player  -  " + Messages.titleCase(h.name()));
		p.add(new LabRow(null, "HP  _" + h.HP + "/" + h.HT + "_", "Full", "1", "Set")).listener(i -> {
			if (i == 0) h.HP = h.HT; else if (i == 1) h.HP = 1;
			else { ask("HP", String.valueOf(h.HP), t -> { try { h.HP = Math.max(1, Long.parseLong(t)); } catch (Exception e){} rebuild(); }); return; }
			rebuild();
		});
		p.add(new LabRow(null, "Strength  _" + h.STR + "_", "-1", "+1", "+5")).listener(i -> {
			h.STR += i == 0 ? -1 : i == 1 ? 1 : 5; h.STR = Math.max(1, h.STR); rebuild();
		});
		p.add(new LabRow(null, "Level  _" + h.lvl + "_  XP " + h.exp + "/" + h.maxExp(), "+1", "+5", "+10")).listener(i -> {
			int times = i == 0 ? 1 : i == 1 ? 5 : 10;
			for (int t = 0; t < times; t++) h.earnExp(h.maxExp() - h.exp, WndArcaneLab.class);
			rebuild();
		});
		p.add(new LabRow(null, "Gold  _" + Dungeon.gold + "_", "+100", "+1000", "Set")).listener(i -> {
			if (i == 0) Dungeon.gold += 100; else if (i == 1) Dungeon.gold += 1000;
			else { ask("Gold", String.valueOf(Dungeon.gold), t -> { try { Dungeon.gold = Math.max(0, Long.parseLong(t)); } catch (Exception e){} rebuild(); }); return; }
			rebuild();
		});
		p.add(new LabRow(null, "Alchemy energy  _" + Dungeon.energy + "_", "+10", "+100")).listener(i -> {
			Dungeon.energy += i == 0 ? 10 : 100; rebuild();
		});
		p.add(new LabRow(null, "Heal, cure and feed", "Do it")).listener(i -> {
			h.HP = h.HT;
			PotionCure();
			Hunger hunger = h.buff(Hunger.class);
			if (hunger != null) hunger.satisfy(Hunger.STARVING);
			h.sprite.emitter().burst(Speck.factory(Speck.HEALING), 6);
			rebuild();
		});
		p.add(new LabRow(null, "Identify everything you carry", "Identify")).listener(i -> {
			for (Item it : h.belongings) it.identify();
			GLog.p("Everything identified.");
		});

		p.add(LabRow.title("Switches (only while the lab is open)"));
		toggle(p, "God mode (take no damage)", ArcaneLab.KEY_GOD);
		toggle(p, "One-hit kills", ArcaneLab.KEY_ONEHIT);
		toggle(p, "No hunger", ArcaneLab.KEY_NOHUNGER);
		toggle(p, "Metrics overlay", ArcaneLab.KEY_METRICS);

		p.add(LabRow.title("Buffs (50 turns)"));
		Class<?>[] buffs = { Haste.class, Invisibility.class, MindVision.class, Levitation.class, Bless.class,
				Adrenaline.class, Recharging.class, MagicalSight.class, Stamina.class, Light.class };
		for (Class<?> b : buffs){
			p.add(new LabRow(null, b.getSimpleName(), "Add", "Remove")).listener(i -> {
				@SuppressWarnings("unchecked") Class<? extends FlavourBuff> fb = (Class<? extends FlavourBuff>) b;
				if (i == 0) Buff.prolong(h, fb, 50f); else Buff.detach(h, fb);
				rebuild();
			});
		}

		p.add(LabRow.title("Give items"));
		p.add(new LabRow(null, "Search: " + (itemFilter.isEmpty() ? "(type to search all items)" : "_" + itemFilter + "_"), "Search", "Clear"))
				.listener(i -> { if (i == 0) ask("Search items", itemFilter, t -> { itemFilter = t; rebuild(); }); else { itemFilter = ""; rebuild(); } });
		if (!itemFilter.isEmpty()){
			int shown = 0;
			for (Catalog cat : Catalog.values()){
				for (Class<?> c : cat.items()){
					if (shown >= 60) break;
					String nm;
					Item sample;
					try { sample = (Item) Reflection.newInstanceUnhandled(c); nm = sample.trueName(); }
					catch (Exception e){ continue; }
					if (!nm.toLowerCase(Locale.ENGLISH).contains(itemFilter.toLowerCase(Locale.ENGLISH))
							&& !c.getSimpleName().toLowerCase(Locale.ENGLISH).contains(itemFilter.toLowerCase(Locale.ENGLISH))) continue;
					shown++;
					p.add(new LabRow(new ItemSprite(sample), Messages.titleCase(nm), "Give", "+3 lvl")).listener(i -> {
						try {
							Item it = (Item) Reflection.newInstanceUnhandled(c);
							it.identify();
							if (i == 1 && it.isUpgradable()) it.upgrade(3);
							if (!it.collect()) Dungeon.level.drop(it, h.pos).sprite.drop();
							GLog.p("Got " + it.name());
						} catch (Exception e){ GLog.w("Can't create " + c.getSimpleName()); }
					});
				}
			}
			if (shown == 0) p.add(new LabRow("Nothing found."));
		}
		done();
	}

	private String itemFilter = "";

	private static void PotionCure(){
		com.shatteredpixel.shatteredpixeldungeon.items.potions.PotionOfHealing.cure(Dungeon.hero);
	}

	private void toggle( LabList p, String text, String key ){
		boolean on = ArcaneLab.flag(key);
		p.add(new LabRow(null, text, "Off", "On")).chipSelected(on ? 1 : 0, true).listener(i -> {
			ArcaneLab.setFlag(key, i == 1);
			if (key.equals(ArcaneLab.KEY_METRICS)) ArcaneMetrics.reset();
			rebuild();
		});
	}

	// =================== WORLD ===================

	private void world(){
		LabList p = start("World  -  floor " + Dungeon.depth + ", turn " + (int) Actor.now());
		p.add(new LabRow(null, "Reveal the whole floor", "Reveal")).listener(i -> {
			Level l = Dungeon.level;
			for (int c = 0; c < l.length(); c++){
				int t = l.map[c];
				if ((Terrain.flags[t] & Terrain.SECRET) != 0) l.discover(c);
				l.visited[c] = true; l.mapped[c] = true;
			}
			GameScene.updateMap();
			GameScene.updateFog();
			Dungeon.observe();
			GLog.p("The floor is revealed.");
		});
		p.add(new LabRow(null, "Seed  _" + com.shatteredpixel.shatteredpixeldungeon.utils.DungeonSeed.convertToCode(Dungeon.seed) + "_", "Copy"))
				.listener(i -> {
					com.badlogic.gdx.Gdx.app.getClipboard().setContents(com.shatteredpixel.shatteredpixeldungeon.utils.DungeonSeed.convertToCode(Dungeon.seed));
					GLog.p("Seed copied.");
				});

		p.add(LabRow.title("Challenges (change the current run)"));
		for (int i = 0; i < Challenges.MASKS.length; i++){
			final int mask = Challenges.MASKS[i];
			boolean on = (Dungeon.challenges & mask) != 0;
			p.add(new LabRow(null, Messages.titleCase(Messages.get(Challenges.class, Challenges.NAME_IDS[i])), "Off", "On"))
					.chipSelected(on ? 1 : 0, true).listener(a -> {
						if (a == 1) Dungeon.challenges |= mask; else Dungeon.challenges &= ~mask;
						rebuild();
					});
		}

		p.add(LabRow.title("Scribe of THE RAT"));
		p.add(new LabRow(null, "Summon the Scribe next to you", "Summon")).listener(i -> {
			spawnAlly = false; spawnCount = 1; spawnAtTile = false;
			placeMobs(ScribeOfTheRat.class, Dungeon.hero.pos);
		});
		p.add(new LabRow(null, "Reset the Scribe quest (closes the lab; finish his testimony to reopen)", "Reset")).listener(i -> {
			ArcaneLab.resetQuestForTesting();
			hide();
			GLog.w("The Scribe's quest is reset. The lab is closed.");
		});
		consoleSection(p);
		done();
	}

	// =================== DATA ===================

	private void data(){
		LabList p = start("Game data, presets and the text editor");
		Data live = ArcaneBalance.layer(Layer.LIVE), dev = ArcaneBalance.layer(Layer.DEVICE),
				pre = ArcaneBalance.layer(Layer.PRESET), ship = ArcaneBalance.layer(Layer.SHIPPED);
		p.add(new LabRow(null, "Priority: Live > Preset > Game data > Shipped. The highest one that sets a value wins."));
		p.add(new LabRow(null, "_Live_ (this run only): " + summary(live), "Edit text", "Clear")).listener(i -> {
			if (i == 0) textEdit("Live edits", Layer.LIVE);
			else { ArcaneBalance.setLayer(Layer.LIVE, new Data()); rebuild(); }
		});
		String pn = ArcaneBalance.presetName();
		p.add(new LabRow(null, "_Preset_: " + (pn == null ? "none loaded" : pn + ", " + summary(pre)), "Edit text", "Unload")).listener(i -> {
			if (ArcaneBalance.presetName() == null) { info("No preset", "Load or create a preset first."); return; }
			if (i == 0) textEdit("Preset " + ArcaneBalance.presetName(), Layer.PRESET);
			else { ArcaneBalance.unloadPreset(); if (editLayer == Layer.PRESET) editLayer = Layer.LIVE; rebuild(); }
		});
		p.add(new LabRow(null, "_Game data_ (this device): " + summary(dev), "Edit text", "Clear")).listener(i -> {
			if (i == 0) textEdit("Game data", Layer.DEVICE);
			else { ArcaneBalance.saveDevice(new Data()); rebuild(); }
		});
		p.add(new LabRow(null, "_Shipped_ with the game: " + summary(ship), "View")).listener(i ->
				info("Shipped balance data", ship.isEmpty() ? "Empty: the game uses its own numbers." : ship.toJson()));

		p.add(LabRow.title("Move edits between layers"));
		p.add(new LabRow(null, "Write Live edits into Game data", "Write")).listener(i -> {
			Data d = merge(dev, live);
			ArcaneBalance.saveDevice(d);
			ArcaneBalance.setLayer(Layer.LIVE, new Data());
			GLog.p("Live edits are now game data on this device.");
			rebuild();
		});
		p.add(new LabRow(null, "Save Live edits as a new preset", "Save")).listener(i ->
				ask("Preset name", "", name -> { ArcaneBalance.savePreset(name, live.copy()); rebuild(); }));
		p.add(new LabRow(null, "Save everything in effect as a new preset", "Save")).listener(i ->
				ask("Preset name", "", name -> { ArcaneBalance.savePreset(name, ArcaneBalance.effective()); rebuild(); }));

		p.add(LabRow.title("Presets"));
		ArrayList<String> presets = ArcaneBalance.presets();
		if (presets.isEmpty()) p.add(new LabRow("No presets yet."));
		for (String name : presets){
			boolean active = name.equals(ArcaneBalance.presetName());
			p.add(new LabRow(null, name + (active ? "  _loaded_" : ""), "Load", "Text", "Delete")).listener(i -> {
				try {
					if (i == 0) ArcaneBalance.loadPreset(name);
					else if (i == 1) { ArcaneBalance.loadPreset(name); textEdit("Preset " + name, Layer.PRESET); return; }
					else ArcaneBalance.deletePreset(name);
				} catch (IllegalArgumentException e){ info("Preset has an error", e.getMessage()); }
				rebuild();
			});
		}

		p.add(LabRow.title("Shipping to phones"));
		p.add(new LabRow(null, "Game data file on this device", "Show path")).listener(i ->
				info("Game data file", ArcaneBalance.deviceFilePath()
						+ "\n\nTo make it the game data for every device, copy it into the project as core/src/main/assets/"
						+ ArcaneBalance.SHIPPED_FILE + " and build again."));
		done();
	}

	private static Data merge( Data low, Data high ){
		Data d = low.copy();
		for (java.util.Map.Entry<String, LinkedHashMap<String, String>> e : high.monsters.entrySet())
			d.monsters.computeIfAbsent(e.getKey(), k -> new LinkedHashMap<>()).putAll(e.getValue());
		d.categories.putAll(high.categories);
		for (java.util.Map.Entry<String, LinkedHashMap<String, Float>> e : high.items.entrySet())
			d.items.computeIfAbsent(e.getKey(), k -> new LinkedHashMap<>()).putAll(e.getValue());
		return d;
	}

	private static String summary( Data d ){
		int stats = 0, items = 0;
		for (LinkedHashMap<String, String> m : d.monsters.values()) stats += m.size();
		for (LinkedHashMap<String, Float> m : d.items.values()) items += m.size();
		if (stats + items + d.categories.size() == 0) return "empty";
		return stats + " monster stats, " + d.categories.size() + " categories, " + items + " item weights";
	}

	private void textEdit( String title, Layer layer ){
		textEdit(title, layer, ArcaneBalance.layer(layer).toJson());
	}

	private void textEdit( String title, Layer layer, String text ){
		WndTextInput.nextIsLarge = true;
		GameScene.show(new WndTextInput(title + "  (JSON)",
				"monsters: { \"Rat\": { \"hp\": \"x2\", \"damage\": \"=3-6\" } }   drops: { \"categories\": { \"POTION\": 10 }, \"items\": { \"POTION\": { \"PotionOfHealing\": 5 } } }",
				text, 30000, true, "Save", "Cancel"){
			@Override
			public void onSelect( boolean positive, String t ) {
				if (!positive) return;
				try {
					Data d = Data.fromJson(t);
					switch (layer){
						case DEVICE: ArcaneBalance.saveDevice(d); break;
						case PRESET: ArcaneBalance.savePreset(ArcaneBalance.presetName(), d); ArcaneBalance.setLayer(Layer.PRESET, d); break;
						default: ArcaneBalance.setLayer(Layer.LIVE, d);
					}
					GLog.p(title + " saved.");
					rebuild();
				} catch (IllegalArgumentException e){
					//keep the text so nothing typed is lost
					GameScene.show(new WndMessage("_Not saved_\n\n" + e.getMessage()){
						@Override
						public void hide() {
							super.hide();
							textEdit(title, layer, t);
						}
					});
				}
			}
		});
	}

	// =================== CONSOLE ===================

	private void consoleSection( LabList p ){
		p.add(LabRow.title("Console"));
		p.add(new LabRow(null, "Open the command console", "Open")).listener(i -> {
			ScrollOfDebug s = Dungeon.hero.belongings.getItem(ScrollOfDebug.class);
			if (s == null) { s = new ScrollOfDebug(); }
			hide();
			s.doRead();
		});
		String[][] cmds = {
				{"goto 15", "go to floor 15"},
				{"spawn goo", "spawn a monster next to you"},
				{"give plate +10", "give an item (with upgrades)"},
				{"give potionofstrength x5", "give 5 of an item"},
				{"affect haste 100", "add a buff for 100 turns"},
				{"set alarmtrap", "place a trap on a tile"},
				{"seed fire 10", "place fire, gas or water"},
				{"use dungeon gold 5000", "run a game method"},
				{"inspect hero", "list what an object can do"},
				{"!!", "repeat the last command"},
				{"help", "full help"}
		};
		for (String[] c : cmds) p.add(new LabRow(null, "_" + c[0] + "_  " + c[1], "Use")).listener(i -> {
			ScrollOfDebug.prefill = c[0];
			ScrollOfDebug s = Dungeon.hero.belongings.getItem(ScrollOfDebug.class);
			if (s == null) s = new ScrollOfDebug();
			hide();
			s.doRead();
		});
		p.add(new LabRow(null, "Tap Use to open the console with that command ready to edit. PC: F8 opens the lab, F9 the console."));
	}

	@Override
	public void hide() {
		super.hide();
	}
}
