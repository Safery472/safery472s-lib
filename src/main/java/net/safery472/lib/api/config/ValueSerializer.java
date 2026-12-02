// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config;

/**
 * Converts a field value into a TOML-storable value.
 *
 * <p>Implementations must be stateless and thread-safe; instances are cached
 * and shared across fields. Returning {@code null} signals "skip this key",
 * which is useful for omitting default values on write.</p>
 *
 * @param <T> the value type accepted by this serializer
 */
public interface ValueSerializer<T> {
	/**
	 * Converts {@code value} to a TOML-storable representation.
	 *
	 * @param value the field value to encode
	 * @return the encoded value, or {@code null} to skip writing the key
	 * @throws IllegalArgumentException if {@code value} cannot be encoded
	 */
	Object serialize(T value);
}