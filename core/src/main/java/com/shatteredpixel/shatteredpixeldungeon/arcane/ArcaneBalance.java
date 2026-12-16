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

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import com.badlogic.gdx.utils.JsonWriter;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.actors.Char;
import com.shatteredpixel.shatteredpixeldungeon.actors.mobs.Mob;
import com.shatteredpixel.shatteredpixeldungeon.items.Generator;
import com.shatteredpixel.shatteredpixeldungeon.journal.Bestiary;
import com.watabou.noosa.Game;
import com.watabou.utils.FileUtils;
import com.watabou.utils.Random;
import com.watabou.utils.Reflection;
import com.badlogic.gdx.Gdx;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

//Arcane: the central balance layer. Every monster and every drop table passes through it.
//
//Layers, lowest to highest priority:
//   SHIPPED  assets/data/arcane_balance.json   (bundled with the game: the real game data on every device)
//   DEVICE   arcane/balance.json               (this device's game data, written by "save as game data")
//   PRESET   arcane/presets/<name>.json        (named, loadable set of overrides)
//   LIVE     memory only                       (current run, gone when the game closes or a new run starts)
//
//Monster stats are written as  "x1.5" (multiply the game's own value) or "=40" / "=5-10" (exact value / range).
//Drop weights are plain numbers.
public class ArcaneBalance {

	public enum Layer { SHIPPED, DEVICE, PRESET, LIVE }

	public static final String[] STATS = { "hp", "damage", "accuracy", "evasion", "armor", "speed", "exp", "loot" };

	public static final String SHIPPED_FILE = "data/arcane_balance.json";
	public static final String DEVICE_FILE  = "arcane/balance.json";
	public static final String PRESET_DIR   = "arcane/presets/";
	public static final String KEY_PRESET   = "arcane_active_preset";

	//(iOS/RoboVM has no Map.computeIfAbsent or String.join, so these small helpers stand in)
	public static <K, V> LinkedHashMap<String, V> sub( LinkedHashMap<K, LinkedHashMap<String, V>> map, K key ){
		LinkedHashMap<String, V> v = map.get(key);
		if (v == null) { v = new LinkedHashMap<>(); map.put(key, v); }
		return v;
	}

	public static String joined( String[] parts ){
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < parts.length; i++) { if (i > 0) b.append(", "); b.append(parts[i]); }
		return b.toString();
	}

	public static class Data {
		//monster class simple name (or "*" for every monster) -> stat -> value string
		public LinkedHashMap<String, LinkedHashMap<String, String>> monsters = new LinkedHashMap<>();
		//generator category -> weight of the category in the overall item deck
		public LinkedHashMap<String, Float> categories = new LinkedHashMap<>();
		//generator category -> item class simple name -> weight inside that category
		public LinkedHashMap<String, LinkedHashMap<String, Float>> items = new LinkedHashMap<>();

		public boolean isEmpty(){
			return monsters.isEmpty() && categories.isEmpty() && items.isEmpty();
		}

		public Data copy(){
			Data d = new Data();
			for (Map.Entry<String, LinkedHashMap<String, String>> e : monsters.entrySet())
				d.monsters.put(e.getKey(), new LinkedHashMap<>(e.getValue()));
			d.categories.putAll(categories);
			for (Map.Entry<String, LinkedHashMap<String, Float>> e : items.entrySet())
				d.items.put(e.getKey(), new LinkedHashMap<>(e.getValue()));
			return d;
		}

		public void setStat( String mob, String stat, String value ){
			if (value == null || value.trim().isEmpty()){
				LinkedHashMap<String, String> m = monsters.get(mob);
				if (m != null) { m.remove(stat); if (m.isEmpty()) monsters.remove(mob); }
			} else {
				String err = validate(stat, value);
				if (err != null) throw new IllegalArgumentException(err);
				sub(monsters, mob).put(stat, value.trim());
			}
		}

		// ---------- JSON ----------

		public String toJson(){
			JsonValue root = new JsonValue(JsonValue.ValueType.object);
			JsonValue mons = new JsonValue(JsonValue.ValueType.object);
			for (Map.Entry<String, LinkedHashMap<String, String>> e : monsters.entrySet()){
				JsonValue m = new JsonValue(JsonValue.ValueType.object);
				for (Map.Entry<String, String> s : e.getValue().entrySet()) m.addChild(s.getKey(), new JsonValue(s.getValue()));
				mons.addChild(e.getKey(), m);
			}
			root.addChild("monsters", mons);
			JsonValue drops = new JsonValue(JsonValue.ValueType.object);
			JsonValue cats = new JsonValue(JsonValue.ValueType.object);
			for (Map.Entry<String, Float> e : categories.entrySet()) cats.addChild(e.getKey(), new JsonValue(e.getValue()));
			drops.addChild("categories", cats);
			JsonValue its = new JsonValue(JsonValue.ValueType.object);
			for (Map.Entry<String, LinkedHashMap<String, Float>> e : items.entrySet()){
				JsonValue c = new JsonValue(JsonValue.ValueType.object);
				for (Map.Entry<String, Float> i : e.getValue().entrySet()) c.addChild(i.getKey(), new JsonValue(i.getValue()));
				its.addChild(e.getKey(), c);
			}
			drops.addChild("items", its);
			root.addChild("drops", drops);
			return root.prettyPrint(JsonWriter.OutputType.json, 60);
		}

		//throws IllegalArgumentException with a readable message on any problem
		public static Data fromJson( String text ){
			Data d = new Data();
			if (text == null || text.trim().isEmpty()) return d;
			JsonValue root;
			try {
				root = new JsonReader().parse(text);
			} catch (Exception e){
				throw new IllegalArgumentException("Not valid JSON: " + e.getMessage());
			}
			if (root == null || !root.isObject()) throw new IllegalArgumentException("The top level must be { ... }");
			for (JsonValue part = root.child; part != null; part = part.next){
				if (part.name.equals("monsters")){
					for (JsonValue m = part.child; m != null; m = m.next){
						if (!m.name.equals("*") && mobClass(m.name) == null)
							throw new IllegalArgumentException("Unknown monster: " + m.name);
						for (JsonValue s = m.child; s != null; s = s.next){
							if (!Arrays.asList(STATS).contains(s.name))
								throw new IllegalArgumentException(m.name + ": unknown stat '" + s.name + "' (use " + joined(STATS) + ")");
							d.setStat(m.name, s.name, s.asString());
						}
					}
				} else if (part.name.equals("drops")){
					for (JsonValue sub = part.child; sub != null; sub = sub.next){
						if (sub.name.equals("categories")){
							for (JsonValue c = sub.child; c != null; c = c.next){
								category(c.name);
								d.categories.put(c.name, weight(c, c.name));
							}
						} else if (sub.name.equals("items")){
							for (JsonValue c = sub.child; c != null; c = c.next){
								Generator.Category cat = category(c.name);
								LinkedHashMap<String, Float> map = new LinkedHashMap<>();
								for (JsonValue i = c.child; i != null; i = i.next){
									if (itemIndex(cat, i.name) < 0)
										throw new IllegalArgumentException(c.name + " has no item " + i.name);
									map.put(i.name, weight(i, c.name + "." + i.name));
								}
								d.items.put(c.name, map);
							}
						} else throw new IllegalArgumentException("drops: unknown part '" + sub.name + "' (use categories, items)");
					}
				} else throw new IllegalArgumentException("Unknown section '" + part.name + "' (use monsters, drops)");
			}
			return d;
		}

		private static float weight( JsonValue v, String where ){
			try {
				float f = v.asFloat();
				if (f < 0 || Float.isNaN(f)) throw new NumberFormatException();
				return f;
			} catch (Exception e){
				throw new IllegalArgumentException(where + ": weight must be a number 0 or higher");
			}
		}

		private static Generator.Category category( String name ){
			try {
				return Generator.Category.valueOf(name);
			} catch (Exception e){
				throw new IllegalArgumentException("Unknown drop category: " + name);
			}
		}
	}

	// ---------- values ----------

	//returns null if fine, else an error message
	public static String validate( String stat, String value ){
		String v = value.trim();
		boolean range = stat.equals("damage") || stat.equals("armor");
		try {
			if (v.startsWith("x") || v.startsWith("*")) {
				double m = Double.parseDouble(v.substring(1));
				if (m < 0) return stat + ": multiplier can't be negative";
				return null;
			} else if (v.startsWith("=")) {
				String body = v.substring(1);
				if (range && body.contains("-")) {
					String[] p = body.split("-");
					long lo = Long.parseLong(p[0].trim()), hi = Long.parseLong(p[1].trim());
					if (lo < 0 || hi < lo) return stat + ": range must be low-high with low <= high";
				} else {
					double d = Double.parseDouble(body);
					if (d < 0) return stat + ": value can't be negative";
					if (stat.equals("loot") && d > 1) return "loot: chance is 0 to 1 (e.g. =0.25)";
				}
				return null;
			}
		} catch (Exception e){
			//fall through
		}
		return stat + ": write x1.5 (multiply) or =40" + (range ? " or =5-10" : "") + " (exact)";
	}

	public static double apply( String rule, double base ){
		if (rule == null) return base;
		String v = rule.trim();
		if (v.startsWith("x") || v.startsWith("*")) return base * Double.parseDouble(v.substring(1));
		String body = v.substring(1);
		if (body.contains("-")) {
			String[] p = body.split("-");
			return Random.NormalLongRange(Long.parseLong(p[0].trim()), Long.parseLong(p[1].trim()));
		}
		return Double.parseDouble(body);
	}

	// ---------- layers ----------

	private static final Data[] layers = new Data[Layer.values().length];
	private static String presetName = null;

	public static Data layer( Layer l ){
		if (layers[l.ordinal()] == null) layers[l.ordinal()] = new Data();
		return layers[l.ordinal()];
	}

	public static String presetName(){ return presetName; }

	private static boolean loaded = false;
	public static synchronized void ensureLoaded(){
		if (loaded) return;
		loaded = true;
		try {
			FileHandle shipped = Gdx.files.internal(SHIPPED_FILE);
			if (shipped.exists()) layers[Layer.SHIPPED.ordinal()] = Data.fromJson(shipped.readString("UTF-8"));
		} catch (Exception e){ Game.reportException(e); }
		try {
			if (FileUtils.fileExists(DEVICE_FILE))
				layers[Layer.DEVICE.ordinal()] = Data.fromJson(FileUtils.getFileHandle(DEVICE_FILE).readString("UTF-8"));
		} catch (Exception e){ Game.reportException(e); }
		String p = SPDSettings.getString(KEY_PRESET, "");
		if (!p.isEmpty()){
			try { loadPreset(p); } catch (Exception e){ Game.reportException(e); presetName = null; }
		}
		applyDrops();
	}

	public static void setLayer( Layer l, Data d ){
		layers[l.ordinal()] = d;
		applyDrops();
	}

	//write: "save as game data" for this device
	public static void saveDevice( Data d ){
		FileUtils.getFileHandle(DEVICE_FILE).writeString(d.toJson(), false, "UTF-8");
		setLayer(Layer.DEVICE, d);
	}

	public static String deviceFilePath(){
		return FileUtils.getFileHandle(DEVICE_FILE).file().getAbsolutePath();
	}

	public static ArrayList<String> presets(){
		ArrayList<String> out = new ArrayList<>();
		for (String f : FileUtils.filesInDir(PRESET_DIR)) if (f.endsWith(".json")) out.add(f.substring(0, f.length()-5));
		java.util.Collections.sort(out);
		return out;
	}

	public static void savePreset( String name, Data d ){
		FileUtils.getFileHandle(PRESET_DIR + safe(name) + ".json").writeString(d.toJson(), false, "UTF-8");
	}

	public static Data readPreset( String name ){
		return Data.fromJson(FileUtils.getFileHandle(PRESET_DIR + safe(name) + ".json").readString("UTF-8"));
	}

	public static void loadPreset( String name ){
		Data d = readPreset(name);
		presetName = safe(name);
		SPDSettings.put(KEY_PRESET, presetName);
		setLayer(Layer.PRESET, d);
	}

	public static void unloadPreset(){
		presetName = null;
		SPDSettings.put(KEY_PRESET, "");
		setLayer(Layer.PRESET, new Data());
	}

	public static void deletePreset( String name ){
		FileUtils.deleteFile(PRESET_DIR + safe(name) + ".json");
		if (safe(name).equals(presetName)) unloadPreset();
	}

	public static String safe( String name ){
		String s = name.trim().replaceAll("[^A-Za-z0-9 _-]", "");
		return s.isEmpty() ? "preset" : s;
	}

	//live layer lasts for the current run
	public static void onNewRun(){
		layers[Layer.LIVE.ordinal()] = new Data();
		applyDrops();
	}

	//every layer merged, highest priority wins per key
	public static Data effective(){
		ensureLoaded();
		Data out = new Data();
		for (Layer l : Layer.values()){
			Data d = layers[l.ordinal()];
			if (d == null) continue;
			for (Map.Entry<String, LinkedHashMap<String, String>> e : d.monsters.entrySet())
				sub(out.monsters, e.getKey()).putAll(e.getValue());
			out.categories.putAll(d.categories);
			for (Map.Entry<String, LinkedHashMap<String, Float>> e : d.items.entrySet())
				sub(out.items, e.getKey()).putAll(e.getValue());
		}
		return out;
	}

	//which layer provides this monster stat (for showing it in the lab), or null
	public static Layer sourceOf( String mob, String stat ){
		Layer found = null;
		for (Layer l : Layer.values()){
			Data d = layers[l.ordinal()];
			if (d != null && d.monsters.containsKey(mob) && d.monsters.get(mob).containsKey(stat)) found = l;
		}
		return found;
	}

	// ---------- monsters ----------

	private static Data cache = null;
	private static void invalidate(){ cache = null; }
	private static Data cached(){
		if (cache == null) cache = effective();
		return cache;
	}

	public static String rule( Class<?> mob, String stat ){
		Data d = cached();
		LinkedHashMap<String, String> m = d.monsters.get(mob.getSimpleName());
		if (m != null && m.containsKey(stat)) return m.get(stat);
		LinkedHashMap<String, String> all = d.monsters.get("*");
		if (all != null && all.containsKey(stat)) return all.get(stat);
		return null;
	}

	//called once when a monster first enters a level
	public static void onMobSpawn( Mob mob ){
		String hp = rule(mob.getClass(), "hp");
		if (hp != null && mob.HT > 0){
			double pct = mob.HP / (double) mob.HT;
			mob.HT = Math.max(1, Math.round(apply(hp, mob.HT)));
			mob.HP = Math.max(1, Math.round(mob.HT * pct));
		}
		String exp = rule(mob.getClass(), "exp");
		if (exp != null) mob.EXP = Math.max(0, Math.round(apply(exp, mob.EXP)));
		String spd = rule(mob.getClass(), "speed");
		if (spd != null) mob.setBaseSpeed((float) Math.max(0.05, apply(spd, mob.getBaseSpeed())));
		String loot = rule(mob.getClass(), "loot");
		if (loot != null) mob.setBaseLootChance((float) Math.max(0, Math.min(1, apply(loot, mob.getBaseLootChance()))));
	}

	public static double damage( Char attacker, double dmg ){
		if (!(attacker instanceof Mob)) return dmg;
		String r = rule(attacker.getClass(), "damage");
		return r == null ? dmg : apply(r, dmg);
	}

	public static float accuracy( Char attacker, float acc ){
		if (!(attacker instanceof Mob)) return acc;
		String r = rule(attacker.getClass(), "accuracy");
		return r == null ? acc : (float) apply(r, acc);
	}

	public static float evasion( Char defender, float def ){
		if (!(defender instanceof Mob)) return def;
		String r = rule(defender.getClass(), "evasion");
		return r == null ? def : (float) apply(r, def);
	}

	public static long armor( Char defender, long dr ){
		if (!(defender instanceof Mob)) return dr;
		String r = rule(defender.getClass(), "armor");
		return r == null ? dr : Math.max(0, Math.round(apply(r, dr)));
	}

	// ---------- registry ----------

	private static LinkedHashMap<String, Class<?>> mobs;
	public static synchronized LinkedHashMap<String, Class<?>> mobClasses(){
		if (mobs == null){
			mobs = new LinkedHashMap<>();
			for (Bestiary b : Bestiary.values()){
				if (b == Bestiary.TRAP || b == Bestiary.PLANT) continue;
				for (Class<?> c : b.entities()){
					if (Mob.class.isAssignableFrom(c)) mobs.put(c.getSimpleName(), c);
				}
			}
		}
		return mobs;
	}

	public static Class<?> mobClass( String simpleName ){
		return mobClasses().get(simpleName);
	}

	public static int itemIndex( Generator.Category cat, String simpleName ){
		if (cat.classes == null) return -1;
		for (int i = 0; i < cat.classes.length; i++) if (cat.classes[i].getSimpleName().equals(simpleName)) return i;
		return -1;
	}

	// ---------- drops ----------

	private static class Snapshot {
		float first, second;
		float[] probs, def, def2, total;
	}
	private static final LinkedHashMap<Generator.Category, Snapshot> originals = new LinkedHashMap<>();
	private static final java.util.HashSet<Generator.Category> touched = new java.util.HashSet<>();

	private static float[] c( float[] a ){ return a == null ? null : a.clone(); }

	private static void snapshot(){
		if (!originals.isEmpty()) return;
		for (Generator.Category cat : Generator.Category.values()){
			Snapshot s = new Snapshot();
			s.first = cat.firstProb; s.second = cat.secondProb;
			s.probs = c(cat.probs); s.def = c(cat.defaultProbs); s.def2 = c(cat.defaultProbs2); s.total = c(cat.defaultProbsTotal);
			originals.put(cat, s);
		}
	}

	//the game's own weight for an item, before any lab edit
	public static float originalWeight( Generator.Category cat, int index ){
		snapshot();
		Snapshot s = originals.get(cat);
		float[] a = s.total != null ? s.total : (s.def != null ? s.def : s.probs);
		return a == null || index >= a.length ? 0 : a[index];
	}

	public static float originalCategoryWeight( Generator.Category cat ){
		snapshot();
		Snapshot s = originals.get(cat);
		return (s.first + s.second) / 2f;
	}

	public static void applyDrops(){
		invalidate();
		snapshot();
		Data d = effective();
		cache = d;
		for (Generator.Category cat : Generator.Category.values()){
			Snapshot s = originals.get(cat);
			Float cw = d.categories.get(cat.name());
			cat.firstProb = cw != null ? cw : s.first;
			cat.secondProb = cw != null ? cw : s.second;
			LinkedHashMap<String, Float> it = d.items.get(cat.name());
			float[] probs = c(s.probs), def = c(s.def), def2 = c(s.def2), total = c(s.total);
			if (it != null){
				for (Map.Entry<String, Float> e : it.entrySet()){
					int i = itemIndex(cat, e.getKey());
					if (i < 0) continue;
					float w = e.getValue();
					if (probs != null && i < probs.length) probs[i] = w;
					if (def != null && i < def.length) def[i] = w;
					if (def2 != null && i < def2.length) def2[i] = w;
					if (total != null && i < total.length) total[i] = w * 2;
				}
			}
			cat.defaultProbs = def; cat.defaultProbs2 = def2; cat.defaultProbsTotal = total;
			if (it != null || touched.contains(cat) || cat.probs == null) cat.probs = probs;
			if (it != null) touched.add(cat); else touched.remove(cat);
		}
		Generator.generalReset();
	}
}
