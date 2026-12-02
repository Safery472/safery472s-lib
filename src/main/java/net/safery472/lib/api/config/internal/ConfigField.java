// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config.internal;

import net.safery472.lib.api.config.ValueDeserializer;
import net.safery472.lib.api.config.ValueSerializer;
import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Field;
import java.util.Objects;

/**
 * Immutable description of a bindable field discovered by
 * {@link ConfigFieldScanner}.
 *
 * <p>Holds the reflective {@link Field} together with its resolved name,
 * optional TOML comment lines, and the codecs configured through
 * {@link net.safery472.lib.api.config.ValueCodec}. A {@code null} codec means
 * "use the default implementation"; the binder never sees an unset default
 * as a real instance.</p>
 *
 * @param field        the reflective field handle
 * @param name         the field name, used as the TOML key
 * @param comment      TOML comment lines to emit on write, possibly empty
 * @param serializer   custom serializer, or {@code null} for the default
 * @param deserializer custom deserializer, or {@code null} for the default
 * @param section      whether the field is a nested {@code ConfigSection}
 */
public record ConfigField(
	@NotNull Field field,
	@NotNull String name,
	@NotNull String[] comment,
	ValueSerializer<?> serializer,
	ValueDeserializer<?> deserializer,
	boolean section
) {
	public ConfigField {
		Objects.requireNonNull(field);
		Objects.requireNonNull(name);
		Objects.requireNonNull(comment);
	}
}