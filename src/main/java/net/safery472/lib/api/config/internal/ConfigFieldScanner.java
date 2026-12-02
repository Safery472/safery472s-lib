// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config.internal;

import net.safery472.lib.api.config.*;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Scans {@link ConfigSection} subclasses for
 * bindable fields and caches the result per class.
 *
 * <p>A field is bindable when it is non-static, non-transient and not
 * annotated with {@link Ignore}. Nested
 * {@code ConfigSection} fields are flagged as sections and never carry a
 * codec; all other fields may declare a {@link ValueCodec}.
 * Scanned lists are ordered parent-first and are immutable, so callers may
 * share them freely.</p>
 */
public class ConfigFieldScanner {
	/** Cache of scanned field lists, keyed by the section class. */
	private static final Map<Class<?>, List<ConfigField>> CACHE = new ConcurrentHashMap<>();

	private ConfigFieldScanner() {}

	/**
	 * Returns the bindable fields of the given section type, scanning and
	 * caching on first use.
	 */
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
				boolean section = ConfigSection.class.isAssignableFrom(field.getType());

				// Nested sections are handled recursively and never go through
				// a codec, so only scalar fields are inspected here.
				ValueDeserializer<?> deserializer = null;
				ValueSerializer<?> serializer = null;
				if (!section) {
					ValueCodec codec = field.getAnnotation(ValueCodec.class);
					if (codec != null) {
						deserializer = ValueCodecs.deserializerOf(codec);
						serializer = ValueCodecs.serializerOf(codec);
					}
				}

				list.add(new ConfigField(field, field.getName(), comment, serializer, deserializer, section));
			}
		}
		// place the parent fields before child fields
		Collections.reverse(list);
		return List.copyOf(list);
	}
}
