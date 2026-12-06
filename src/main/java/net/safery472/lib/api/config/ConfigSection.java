// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config;

import net.safery472.lib.api.config.internal.BuiltinCodecs;
import net.safery472.lib.api.config.internal.TomlBinder;
import org.tomlj.MutableTomlTable;

import java.util.Map;

/**
 * Base class for a group of related config fields.
 *
 * <p>Sections are the unit of binding: subclasses declare fields, optionally
 * annotate them with {@link Comment}, {@link Ignore} and {@link ValueCodec},
 * and delegate serialization through {@link #writeTo}/{@link #readFrom}.
 * Nested sections are supported by declaring a field whose type is itself a
 * {@code ConfigSection}; such fields are handled structurally and ignore
 * codecs.</p>
 *
 * <p>{@link #toMap()} returns a plain-map snapshot of the current values,
 * which is handy for logging and for handing the state to code that does not
 * want to know about the section class.</p>
 */
public abstract class ConfigSection {
	static {
		// One-time registration of the codecs for the types that are common in
		// configs. Reflection failures (Minecraft classes missing outside a
		// Minecraft runtime, method-signature drift on a different mapping) are
		// swallowed so the class stays usable; JVM-fatal errors are not caught.
		try {
			BuiltinCodecs.register();
		}
		catch (Exception | LinkageError ignored) {
			// Java-side codecs that registered before the failure remain in place.
		}
	}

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

	/**
	 * Returns a plain-map snapshot of the current values.
	 *
	 * <p>Nested sections, section lists and section maps are flattened the same
	 * way a save would write them, so the map mirrors the TOML structure
	 * without the table objects. The returned map is detached: mutating it does
	 * not affect this section, and later changes to this section do not appear
	 * in it.</p>
	 */
	public final Map<String, Object> toMap() {
		return TomlBinder.toMap(this);
	}
}