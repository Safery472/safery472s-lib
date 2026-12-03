// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config;

import net.safery472.lib.api.config.internal.TomlBinder;
import org.tomlj.MutableTomlTable;

/**
 * Base class for a group of related config fields.
 *
 * <p>Sections are the unit of binding: subclasses declare fields, optionally
 * annotate them with {@link Comment}, {@link Ignore} and {@link ValueCodec},
 * and delegate serialization through {@link #writeTo}/{@link #readFrom}.
 * Nested sections are supported by declaring a field whose type is itself a
 * {@code ConfigSection}; such fields are handled structurally and ignore
 * codecs.</p>
 */
public abstract class ConfigSection {
	/**
	 * Validates the current values, repairing them in place if needed.
	 *
	 * <p>Implementations should fix recoverable problems (clamping, defaulting)
	 * and throw {@link RuntimeException} for the rest. The binder
	 * itself never calls this; {@link Config} invokes it after every load and
	 * before every save.</p>
	 *
	 * @throws RuntimeException if the values cannot be repaired
	 */
	public abstract void validate() throws RuntimeException;

	/**
	 * Writes this section into {@code target} at the given dotted {@code path}.
	 *
	 * <p>An empty path binds to {@code target} itself; otherwise the section is
	 * placed in the sub-table named by {@code path}.</p>
	 */
	public final void writeTo(MutableTomlTable target, String path) {
		TomlBinder.write(this, target, path);
	}

	/**
	 * Reads this section from {@code source} at the given dotted {@code path}.
	 *
	 * <p>Missing tables and keys are skipped, leaving existing values in place.
	 * Nested sections are populated in place so externally held references stay
	 * valid across reloads.</p>
	 */
	public final void readFrom(MutableTomlTable source, String path) {
		TomlBinder.read(this, source, path);
	}
}