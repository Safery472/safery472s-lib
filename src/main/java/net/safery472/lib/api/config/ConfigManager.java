// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Simple registry that fans lifecycle calls out to a set of {@link Config}
 * instances.
 *
 * <p>Configs are stored in registration order and the list is exposed as an
 * unmodifiable view. The {@code *All} methods iterate in that order, so a
 * config registered earlier is initialized/saved before later ones.</p>
 *
 * <p>{@code refreshAll}, {@code saveAll} and {@code loadAll} do not stop at
 * the first failure: every config is attempted and the ones that reported
 * failure are returned, in registration order, so the caller can decide what
 * to do about them.</p>
 */
public class ConfigManager {
	private final List<Config> configs = new ArrayList<>();

	/** Registers a config for lifecycle fan-out. */
	public void register(Config config) {
		Objects.requireNonNull(config);
		configs.add(config);
	}

	/** Returns an unmodifiable view of the registered configs. */
	public List<Config> configs() {
		return Collections.unmodifiableList(configs);
	}

	/** Calls {@link Config#init()} on every registered config. */
	public void initAll() {
		configs.forEach(Config::init);
	}

	/**
	 * Calls {@link Config#refresh()} on every registered config.
	 *
	 * @return the configs that failed to reload, in registration order;
	 *         empty when every config reloaded successfully
	 */
	public List<Config> refreshAll() {
		List<Config> failed = new ArrayList<>();
		for (Config config : configs) {
			if (!config.refresh()) failed.add(config);
		}
		return failed;
	}

	/**
	 * Calls {@link Config#save()} on every registered config.
	 *
	 * @return the configs that failed to save, in registration order;
	 *         empty when every config was written successfully
	 */
	public List<Config> saveAll() {
		List<Config> failed = new ArrayList<>();
		for (Config config : configs) {
			if (!config.save()) failed.add(config);
		}
		return failed;
	}

	/**
	 * Calls {@link Config#load()} on every registered config.
	 *
	 * @return the configs that failed to load, in registration order;
	 *         empty when every config loaded successfully
	 */
	public List<Config> loadAll() {
		List<Config> failed = new ArrayList<>();
		for (Config config : configs) {
			if (!config.load()) failed.add(config);
		}
		return failed;
	}
}