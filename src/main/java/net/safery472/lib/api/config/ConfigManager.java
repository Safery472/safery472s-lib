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

	/** Calls {@link Config#refresh()} on every registered config. */
	public void refreshAll() {
		configs.forEach(Config::refresh);
	}

	/** Calls {@link Config#save()} on every registered config. */
	public void saveAll() {
		configs.forEach(Config::save);
	}

	/** Calls {@link Config#load()} on every registered config. */
	public void loadAll() {
		configs.forEach(Config::load);
	}
}
