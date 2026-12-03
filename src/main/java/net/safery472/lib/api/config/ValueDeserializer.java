// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config;

/**
 * Converts a raw TOML value into a field value.
 *
 * <p>Implementations must be stateless and thread-safe; instances are cached
 * and shared across fields. The {@code type} argument is the target field's
 * declared type, which lets a single deserializer serve multiple fields.</p>
 *
 * @param <T> the value type produced by this deserializer
 */
public interface ValueDeserializer<T> {
	/**
	 * Converts {@code obj} to an instance of {@code type}.
	 *
	 * @param raw  the raw value as read from TOML
	 * @param type the target field type
	 * @return the converted value
	 * @throws IllegalArgumentException if {@code obj} cannot be converted
	 */
	T deserialize(Object raw, Class<?> type);
}