// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config;

import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.tomlj.MutableTomlTable;
import org.tomlj.Toml;
import org.tomlj.TomlParseResult;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;

/**
 * Base class for file-backed configuration roots.
 *
 * <p>Each instance is bound to a {@link Path} and a {@link Logger}. The
 * lifecycle is intentionally explicit: {@link #init()} creates the file from
 * defaults when absent, otherwise loads it; {@link #load()},
 * {@link #refresh()} and {@link #save()} cover the remaining use cases.</p>
 *
 * <p>{@link ConfigSection#validate()} runs after every load and before every
 * save. Its {@link RuntimeException} is caught here and reported
 * through the {@code boolean} return value, so a broken config never
 * propagates out of the lifecycle methods.</p>
 */
public abstract class Config extends ConfigSection {
	private final transient Path path;
	private final transient Logger logger;

	protected Config(@NotNull Path path, @NotNull Logger logger) {
		Objects.requireNonNull(path);
		Objects.requireNonNull(logger);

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
			if (save()) {
				logger.info("Created default config at '{}'.", path);
			}
			else {
				logger.error("Unable to create default config at '{}'.", path);
			}
			return;
		}
		load();
	}

	/** Reloads the file, keeping current values on failure. */
	public final boolean refresh() {
		return load();
	}

	/**
	 * Writes the current values to disk.
	 *
	 * <p>Validation runs first; a config that fails validation is not written.
	 * When the target file already exists and parses cleanly, it is reused as
	 * the backing table so unrelated entries and comments survive the rewrite.
	 * A file with TOML errors is replaced from scratch. The write itself goes
	 * through a sibling {@code .tmp} file and an atomic move, so a crash
	 * mid-write never leaves a truncated config behind.</p>
	 *
	 * @return {@code true} when the file was written; {@code false} when
	 *         validation failed or an I/O error occurred
	 */
	public final boolean save() {
		try {
			try {
				validate();
			}
			catch (RuntimeException exception) {
				logger.error("Failed to validate config '{}', aborting save.", path, exception);
				return false;
			}

			Path directory = path.getParent();
			if (directory != null) {
				Files.createDirectories(directory);
			}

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
			Path temp = path.resolveSibling(path.getFileName() + ".tmp");
			Files.writeString(temp, target.toToml());
			try {
				Files.move(temp, path,
					StandardCopyOption.REPLACE_EXISTING,
					StandardCopyOption.ATOMIC_MOVE);
			}
			catch (AtomicMoveNotSupportedException exception) {
				Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
			}
			finally {
				// Best-effort cleanup: temp is gone after a successful move, and a
				// failed delete must not mask the original error.
				try {
					Files.deleteIfExists(temp);
				}
				catch (IOException ignored) {
					// nothing useful to do here
				}
			}
		}
		catch (IOException exception) {
			logger.error("Failed to save config to '{}'.", path);
			return false;
		}
		return true;
	}

	/**
	 * Reads values from disk into this section.
	 *
	 * <p>Parse errors are logged and leave the current values untouched, but
	 * {@link #validate()} still runs so subclasses can repair derived state.
	 * Missing files are treated the same way: log and validate.</p>
	 *
	 * @return {@code true} when the file was parsed, applied and validated;
	 *         {@code false} when it was missing, unparseable, or validation
	 *         failed
	 */
	public final boolean load() {
		try {
			TomlParseResult result = Toml.parse(path);
			if (result.hasErrors()) {
				logger.error("TOML parse errors in '{}':", path);
				result.errors().forEach(exception -> logger.error("  {}", exception.toString()));
				validateAfterFailure();
				return false;
			}
			readFrom(result, "");
			try {
				validate();
			}
			catch (RuntimeException exception) {
				logger.error("Failed to validate config '{}' after load.", path, exception);
				return false;
			}
			return true;
		}
		catch (IOException exception) {
			logger.error("Failed to read config '{}', keeping current values.", path, exception);
			validateAfterFailure();
			return false;
		}
	}

	/**
	 * Runs {@link #validate()} on a failure path without letting its exception
	 * escape, so the original I/O or parse failure stays the reported cause.
	 */
	private void validateAfterFailure() {
		try {
			validate();
		}
		catch (RuntimeException exception) {
			logger.error("Failed to validate config '{}'.", path, exception);
		}
	}
}