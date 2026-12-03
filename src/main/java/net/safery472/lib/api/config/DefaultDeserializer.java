// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config;

import org.tomlj.TomlTable;

import java.lang.reflect.Array;
import java.time.*;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Default {@link ValueDeserializer} used when a field has no custom codec.
 *
 * <p>Mirrors {@link DefaultSerializer}: numeric narrowing from the TOML
 * {@code Long}/{@code Double} pair, {@link Character} from single-character
 * strings, {@link Enum} from {@link Enum#name()}, the four TOML date-time
 * types plus {@link ZonedDateTime}/{@link Instant}, {@link List}, Java arrays
 * and {@link Map} (from TOML tables). Unsupported target types fail fast with
 * a descriptive message.</p>
 *
 * <p>Because of generic erasure, {@code List} and {@code Map} elements are
 * returned as raw TOML values; strongly typed containers need a custom
 * deserializer. Note that {@link ZonedDateTime} loses its zone id on a
 * write/read round-trip: the serializer reduces it to an
 * {@link OffsetDateTime}, and this class restores a zone using the system
 * default.</p>
 *
 * <p>This class is stateless; {@link #INSTANCE} is the shared instance used by
 * the binder when a field declares no custom codec.</p>
 */
public final class DefaultDeserializer implements ValueDeserializer<Object> {
	/** Shared stateless instance; safe to reuse across fields. */
	public static final DefaultDeserializer INSTANCE = new DefaultDeserializer();

	/** Use {@link #INSTANCE}; the binder never constructs this class reflectively. */
	private DefaultDeserializer() {}

	@Override
	public Object deserialize(Object raw, Class<?> target) {
		// numbers: TOML stores 64-bit integers and doubles
		if (target == int.class || target == Integer.class) return ((Number) raw).intValue();
		if (target == long.class || target == Long.class) return ((Number) raw).longValue();
		if (target == double.class || target == Double.class) return ((Number) raw).doubleValue();
		if (target == float.class || target == Float.class) return ((Number) raw).floatValue();
		if (target == short.class || target == Short.class) return ((Number) raw).shortValue();
		if (target == byte.class || target == Byte.class) return ((Number) raw).byteValue();

		// scalars with a direct TOML representation
		if (target == boolean.class || target == Boolean.class) return raw;
		if (target == String.class) return raw;
		if (target == char.class || target == Character.class) {
			String string = raw.toString();
			if (string.length() != 1) {
				throw new IllegalArgumentException("Expected a single-character string for '"
					+ target.getName() + "', got '" + string + "'.");
			}
			return string.charAt(0);
		}
		if (target.isEnum()) {
			@SuppressWarnings({ "unchecked", "rawtypes" })
			Enum<?> value = Enum.valueOf((Class<? extends Enum>) target.asSubclass(Enum.class), raw.toString());
			return value;
		}

		// java.time: pass TOML natives through, convert the offset-based ones
		if (target == OffsetDateTime.class || target == LocalDateTime.class
			|| target == LocalDate.class || target == LocalTime.class) {
			if (target.isInstance(raw)) return raw;
			throw new IllegalArgumentException("Expected '" + target.getName() + "', got '"
				+ raw.getClass().getName() + "'.");
		}
		if (target == ZonedDateTime.class) {
			if (raw instanceof OffsetDateTime offset) return offset.toZonedDateTime();
			throw new IllegalArgumentException("Expected '" + target.getName() + "', got '"
				+ raw.getClass().getName() + "'.");
		}
		if (target == Instant.class) {
			if (raw instanceof OffsetDateTime offset) return offset.toInstant();
			throw new IllegalArgumentException("Expected '" + target.getName() + "', got '"
				+ raw.getClass().getName() + "'.");
		}

		// containers: List, arrays and Map (from a TOML table)
		if (List.class.isAssignableFrom(target)) {
			if (raw instanceof List<?> list) return list;
			throw new IllegalArgumentException("Expected '" + target.getName() + "', got '"
				+ raw.getClass().getName() + "'.");
		}
		if (target.isArray()) {
			if (!(raw instanceof List<?> list)) {
				throw new IllegalArgumentException("Expected '" + target.getName() + "', got '"
					+ raw.getClass().getName() + "'.");
			}
			// element type is known here, so recurse to convert each element
			Class<?> componentType = target.getComponentType();
			Object array = Array.newInstance(componentType, list.size());
			for (int i = 0; i < list.size(); i++) {
				Array.set(array, i, deserialize(list.get(i), componentType));
			}
			return array;
		}
		if (Map.class.isAssignableFrom(target)) {
			Map<?, ?> source;
			if (raw instanceof TomlTable table) {
				source = table.toMap();
			}
			else if (raw instanceof Map<?, ?> map) {
				source = map;
			}
			else {
				throw new IllegalArgumentException("Expected '" + target.getName() + "', got '"
					+ raw.getClass().getName() + "'.");
			}

			// value types are erased, so values stay as raw TOML values
			Map<String, Object> result = new LinkedHashMap<>(source.size());
			for (Map.Entry<?, ?> entry : source.entrySet()) {
				result.put(String.valueOf(entry.getKey()), entry.getValue());
			}
			return result;
		}

		throw new IllegalArgumentException("Unsupported config type: '" + target.getName() + "'.");
	}
}