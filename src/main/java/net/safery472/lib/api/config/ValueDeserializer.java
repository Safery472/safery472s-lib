// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config;

import java.lang.reflect.Type;

/**
 * Converts a raw TOML value into a field value.
 *
 * <p>Implementations must be stateless and thread-safe; instances are cached
 * and shared across fields. The {@code type} argument is the field's declared
 * generic type, so a deserializer can inspect element types of
 * {@code List<T>} and {@code Map<K, V>} instead of only the erased class.</p>
 *
 * @param <T> the value type produced by this deserializer
 */
public interface ValueDeserializer<T> {
	/**
	 * Converts {@code raw} to an instance of {@code type}.
	 *
	 * @param raw  the raw value as read from TOML
	 * @param type the target field type, possibly parameterized
	 * @return the converted value
	 * @throws IllegalArgumentException if {@code raw} cannot be converted
	 */
	T deserialize(Object raw, Type type);
}