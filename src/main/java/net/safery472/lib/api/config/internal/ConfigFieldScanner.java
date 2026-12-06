// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config.internal;

import net.safery472.lib.api.config.*;
import org.jetbrains.annotations.NotNull;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Scans {@link net.safery472.lib.api.config.ConfigSection} subclasses for
 * bindable fields and caches the result per class.
 *
 * <p>A field is bindable when it is non-static, non-transient and not
 * annotated with {@link net.safery472.lib.api.config.Ignore}. A field is a
 * section when its type extends {@code ConfigSection}, a section list when
 * it is a {@code List<T>} whose {@code T} extends {@code ConfigSection}
 * (a TOML array of tables), and a section map when it is a
 * {@code Map<String, V>} whose {@code V} extends {@code ConfigSection}
 * (a set of named child sub-tables). Sections carry no codec; all other
 * fields may declare a {@link net.safery472.lib.api.config.ValueCodec}.</p>
 */
public class ConfigFieldScanner {
	/** Cache of scanned field lists, keyed by the section class. */
	private static final Map<Class<?>, List<ConfigField>> CACHE = new ConcurrentHashMap<>();

	private ConfigFieldScanner() {}

	/** Returns the bindable fields of the given section type, scanning and caching on first use. */
	public static List<ConfigField> fieldsOf(Class<?> type) {
		return CACHE.computeIfAbsent(type, ConfigFieldScanner::scan);
	}

	/**
	 * Walks the class hierarchy from {@code type} up to (excluding)
	 * {@code ConfigSection}, collecting bindable fields. The resulting list is
	 * reversed so parent fields appear before child fields.
	 */
	private static List<ConfigField> scan(Class<?> type) {
		List<ConfigField> list = new ArrayList<>();
		for (Class<?> clazz = type; clazz != null && clazz != ConfigSection.class; clazz = clazz.getSuperclass()) {
			for (Field field : clazz.getDeclaredFields()) {
				int modifier = field.getModifiers();
				if (Modifier.isStatic(modifier) || Modifier.isTransient(modifier)) continue;
				if (field.isAnnotationPresent(Ignore.class)) continue;

				field.setAccessible(true);

				Comment annotation = field.getAnnotation(Comment.class);
				String[] comment = annotation == null ? new String[0] : annotation.value();

				ConfigField.Kind kind = getKind(field);

				// Nested sections are handled structurally and never go through
				// a codec, so only scalar fields are inspected here.
				ValueDeserializer<?> deserializer = null;
				ValueSerializer<?> serializer = null;
				if (kind == ConfigField.Kind.SCALAR) {
					ValueCodec codec = field.getAnnotation(ValueCodec.class);
					if (codec != null) {
						deserializer = ValueCodecs.deserializerOf(codec);
						serializer = ValueCodecs.serializerOf(codec);
					}
				}

				list.add(new ConfigField(field, comment, serializer, deserializer, kind));
			}
		}
		// place the parent fields before child fields
		Collections.reverse(list);
		return List.copyOf(list);
	}

	private static ConfigField.@NotNull Kind getKind(Field field) {
		if (ConfigSection.class.isAssignableFrom(field.getType())) {
			return ConfigField.Kind.SECTION;
		}

		if (!(field.getGenericType() instanceof ParameterizedType parameterized)) {
			return ConfigField.Kind.SCALAR;
		}
		if (!(parameterized.getRawType() instanceof Class<?> rawClass)) {
			return ConfigField.Kind.SCALAR;
		}
		Type[] arguments = parameterized.getActualTypeArguments();

		// A List<SomeSection> is an array table; only concrete element types
		// are recognized, wildcards fall through to codec handling.
		if (List.class.isAssignableFrom(rawClass) && arguments.length == 1) {
			if (arguments[0] instanceof Class<?> elementType
				&& ConfigSection.class.isAssignableFrom(elementType)) {
				return ConfigField.Kind.SECTION_LIST;
			}
		}

		// A Map<String, SomeSection> is a named set of sub-tables; string keys
		// are required so the entry names stay valid TOML keys.
		if (Map.class.isAssignableFrom(rawClass) && arguments.length == 2) {
			if (arguments[0] == String.class
				&& arguments[1] instanceof Class<?> valueType
				&& ConfigSection.class.isAssignableFrom(valueType)) {
				return ConfigField.Kind.SECTION_MAP;
			}
		}

		return ConfigField.Kind.SCALAR;
	}
}