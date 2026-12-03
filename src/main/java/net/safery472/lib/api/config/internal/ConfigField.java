// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config.internal;

import net.safery472.lib.api.config.ValueDeserializer;
import net.safery472.lib.api.config.ValueSerializer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Objects;

/**
 * Immutable description of a bindable field discovered by
 * {@link ConfigFieldScanner}.
 *
 * <p>Holds the reflective {@link Field} together with its optional TOML
 * comment lines, the codecs configured through
 * {@link net.safery472.lib.api.config.ValueCodec}, and the {@link Kind} of
 * binding the field participates in. A {@code null} codec means "use the
 * default implementation".</p>
 *
 * @param field        the reflective field handle
 * @param comment      TOML comment lines to emit on write, possibly empty
 * @param serializer   custom serializer, or {@code null} for the default
 * @param deserializer custom deserializer, or {@code null} for the default
 * @param kind         how the field is bound to TOML
 */
public record ConfigField(
	@NotNull Field field,
	@NotNull String[] comment,
	ValueSerializer<?> serializer,
	ValueDeserializer<?> deserializer,
	@NotNull Kind kind
) {
	public ConfigField {
		Objects.requireNonNull(field);
		Objects.requireNonNull(comment);
		Objects.requireNonNull(kind);
	}

	/** The field name, used as the TOML key. */
	public String name() {
		return field.getName();
	}

	/** Whether the field is a single nested {@code ConfigSection}. */
	public boolean section() {
		return kind == Kind.SECTION;
	}

	/** Whether the field is a {@code List} of {@code ConfigSection}. */
	public boolean sectionList() {
		return kind == Kind.SECTION_LIST;
	}

	/**
	 * The element type of a section list, or {@code null} for any other kind.
	 * Derived from the field's generic type on each call; the field is known
	 * to be a {@code List} when this returns non-null.
	 */
	@Nullable
	public Class<?> elementType() {
		if (kind != Kind.SECTION_LIST) return null;
		if (!(field.getGenericType() instanceof ParameterizedType parameterized)) return null;
		Type argument = parameterized.getActualTypeArguments()[0];
		return argument instanceof Class<?> clazz ? clazz : null;
	}

	/** How a field maps onto TOML. */
	public enum Kind {
		/** A scalar or container value, handled by a codec. */
		SCALAR,
		/** A single nested section, written as a sub-table. */
		SECTION,
		/** A list of sections, written as an array of tables. */
		SECTION_LIST
	}
}