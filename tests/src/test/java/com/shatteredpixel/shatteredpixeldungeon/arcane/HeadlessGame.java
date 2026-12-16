/*
 * Arcane Pixel Dungeon - automated tests
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package com.shatteredpixel.shatteredpixeldungeon.arcane;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.headless.HeadlessApplication;
import com.badlogic.gdx.backends.headless.HeadlessApplicationConfiguration;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.shatteredpixel.shatteredpixeldungeon.Dungeon;
import com.shatteredpixel.shatteredpixeldungeon.GamesInProgress;
import com.shatteredpixel.shatteredpixeldungeon.SPDSettings;
import com.shatteredpixel.shatteredpixeldungeon.actors.hero.HeroClass;
import com.shatteredpixel.shatteredpixeldungeon.messages.Languages;
import com.shatteredpixel.shatteredpixeldungeon.messages.Messages;
import com.watabou.noosa.Game;
import com.watabou.utils.FileUtils;
import com.watabou.utils.PlatformSupport;

import java.io.File;

/**
 * Boots just enough of the game to run its logic without a window or GPU:
 * a headless libGDX app, the English strings, settings and a stub platform.
 * Rendering is never touched, so these tests exercise rules and data, not visuals.
 */
public final class HeadlessGame {

	private static boolean started = false;

	private HeadlessGame(){}

	public static synchronized void start(){
		if (started) return;
		started = true;

		HeadlessApplicationConfiguration config = new HeadlessApplicationConfiguration();
		config.updatesPerSecond = -1; //never call render, we drive the logic ourselves
		new HeadlessApplication(new ApplicationAdapter(){}, config);

		Game.version = "Arcane-1.0.0-TEST";
		Game.versionCode = 667;
		Game.platform = new StubPlatform();

		File saves = new File(System.getProperty("java.io.tmpdir"), "arcane-test-saves");
		saves.mkdirs();
		FileUtils.setDefaultFileProperties(com.badlogic.gdx.Files.FileType.Absolute, saves.getAbsolutePath() + "/");
		SPDSettings.set(Gdx.app.getPreferences("arcane-test-settings"));

		Messages.setup(Languages.ENGLISH);
	}

	/** Starts a brand new run with the given hero, like pressing Start on the hero select screen. */
	public static void newRun(HeroClass cls, long seed){
		start();
		GamesInProgress.selectedClass = cls;
		Dungeon.seed = seed;
		Dungeon.init();
	}

	static class StubPlatform extends PlatformSupport {
		@Override public void updateDisplaySize() {}
		@Override public void updateSystemUI() {}
		@Override public boolean connectedToUnmeteredNetwork() { return false; }
		@Override public boolean supportsVibration() { return false; }
		@Override public void setupFontGenerators(int pageSize, boolean systemFont) {}
		@Override protected FreeTypeFontGenerator getGeneratorForString(String input) { return null; }
		@Override public String[] splitforTextBlock(String text, boolean multiline) { return text.split(" "); }
	}
}
