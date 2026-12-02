// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config;

import org.slf4j.Logger;
import org.tomlj.MutableTomlTable;
import org.tomlj.Toml;
import org.tomlj.TomlParseResult;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Base class for file-backed configuration roots.
 *
 * <p>Each instance is bound to a {@link Path} and a {@link Logger}. The
 * lifecycle is intentionally explicit: {@link #init()} creates the file from
 * defaults when absent, otherwise loads it; {@link #load()},
 * {@link #refresh()} and {@link #save()} cover the remaining use cases.
 * Validation is invoked on every load/save so subclasses can enforce
 * invariants after the file has been touched.</p>
 */
public abstract class Config extends ConfigSection {
	private final transient Path path;
	private final transient Logger logger;

	protected Config(Path path, Logger logger) {
		this.path = path;
		this.logger = logger;
	}

	/** Returns the file this config is bound to. */
	public final Path path() {
		return path;
	}

	/**
	 * Ensures the config file exists. When missing, defaults are validated and
	 * written; otherwise the existing file is loaded.
	 */
	public final void init() {
		if (Files.notExists(path)) {
			validate();
			save();
			logger.info("Created default config at '{}'.", path);
			return;
		}
		load();
	}

	/** Reloads the file, keeping current values on failure. */
	public final void refresh() {
		load();
	}

	/**
	 * Writes the current values to disk.
	 *
	 * <p>When the target file already exists and parses cleanly, it is reused
	 * as the backing table so unrelated entries and comments survive the
	 * rewrite. A file with TOML errors is replaced from scratch.</p>
	 */
	public final void save() {
		validate();
		try {
			Files.createDirectories(path.getParent());

			MutableTomlTable target;
			if (Files.exists(path)) {
				TomlParseResult existing = Toml.parse(path);
				if (existing.hasErrors()) {
					logger.warn("Existing config has TOML errors, rewriting from defaults.");
					target = MutableTomlTable.create();
				}
				else  {
					target = existing;
				}
			}
			else {
				target = MutableTomlTable.create();
			}

			writeTo(target, "");
			Files.writeString(path, target.toToml());
		}
		catch (IOException exception) {
			logger.error("Failed to save config to '{}'.", path);
		}
	}

	/**
	 * Reads values from disk into this section.
	 *
	 * <p>Parse errors are logged and leave the current values untouched, but
	 * {@link #validate()} still runs so subclasses can repair derived state.
	 * Missing files are treated the same way: log and validate.</p>
	 */
	public void load() {
		try {
			TomlParseResult result = Toml.parse(path);
			if (result.hasErrors()) {
				logger.error("TOML parse errors in '{}':", path);
				result.errors().forEach(exception -> logger.error("  {}", exception.toString()));
				validate();
				return;
			}
			readFrom(result, "");
			validate();
		}
		catch (IOException exception) {
			logger.error("Failed to read config '{}', keeping current values.", path, exception);
			validate();
		}
	}
}