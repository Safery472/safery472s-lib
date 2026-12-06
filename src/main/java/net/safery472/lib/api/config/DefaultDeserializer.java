// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config;

import org.tomlj.TomlTable;

import java.lang.reflect.Array;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import java.time.*;
import java.util.ArrayList;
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
 * and {@link Map} (from TOML tables).</p>
 *
 * <p>Because the declared {@link Type} is available, {@code List<T>},
 * {@code Map<String, V>} and array element types are deserialized
 * recursively, so {@code List<Integer>} and {@code Map<String, Duration>}
 * produce the expected element types instead of raw TOML values.</p>
 *
 * <p>{@link Object}-typed fields carry the raw TOML value. The codec registry
 * has already had its chance at the string formats it knows, so anything that
 * reaches this class is either a non-string TOML value or a string no
 * registered codec accepted; handing it back unchanged lets the caller keep
 * the original representation.</p>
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
	public Object deserialize(Object raw, Type type) {
		Class<?> target = rawClass(type);

		// Object fields carry the raw TOML value: the registry chain has
		// already been tried on the string formats it knows, and anything
		// that fell through here is either a plain TOML value or a string no
		// registered codec accepted. Handing it back unchanged keeps the
		// original representation.
		if (target == Object.class) return raw;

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
			throw mismatch(target, raw);
		}
		if (target == ZonedDateTime.class) {
			if (raw instanceof OffsetDateTime offset) return offset.toZonedDateTime();
			throw mismatch(target, raw);
		}
		if (target == Instant.class) {
			if (raw instanceof OffsetDateTime offset) return offset.toInstant();
			throw mismatch(target, raw);
		}

		// List<T>: deserialize each element against T when it is known
		if (List.class.isAssignableFrom(target)) {
			if (!(raw instanceof List<?> list)) throw mismatch(target, raw);
			if (type instanceof ParameterizedType parameterized) {
				Type elementType = parameterized.getActualTypeArguments()[0];
				List<Object> result = new ArrayList<>(list.size());
				for (Object element : list) {
					result.add(deserialize(element, elementType));
				}
				return result;
			}
			return list;
		}

		// arrays: element type is always concrete
		if (target.isArray()) {
			if (!(raw instanceof List<?> list)) throw mismatch(target, raw);
			Class<?> componentType = target.getComponentType();
			Object array = Array.newInstance(componentType, list.size());
			for (int i = 0; i < list.size(); i++) {
				Array.set(array, i, deserialize(list.get(i), componentType));
			}
			return array;
		}

		// Map<String, V>: deserialize each value against V when it is known
		if (Map.class.isAssignableFrom(target)) {
			Map<?, ?> source;
			if (raw instanceof TomlTable table) {
				source = table.toMap();
			}
			else if (raw instanceof Map<?, ?> map) {
				source = map;
			}
			else {
				throw mismatch(target, raw);
			}

			Map<String, Object> result = new LinkedHashMap<>(source.size());
			if (type instanceof ParameterizedType parameterized) {
				Type valueType = parameterized.getActualTypeArguments()[1];
				for (Map.Entry<?, ?> entry : source.entrySet()) {
					result.put(String.valueOf(entry.getKey()), deserialize(entry.getValue(), valueType));
				}
			}
			else {
				for (Map.Entry<?, ?> entry : source.entrySet()) {
					result.put(String.valueOf(entry.getKey()), entry.getValue());
				}
			}
			return result;
		}

		throw new IllegalArgumentException("Unsupported config type: '" + target.getName() + "'.");
	}

	/** Resolves the raw class behind a {@link Type}, falling back to its bound. */
	private static Class<?> rawClass(Type type) {
		if (type instanceof Class<?> clazz) return clazz;
		if (type instanceof ParameterizedType parameterized) {
			return (Class<?>) parameterized.getRawType();
		}
		if (type instanceof GenericArrayType arrayType) {
			Class<?> component = rawClass(arrayType.getGenericComponentType());
			return Array.newInstance(component, 0).getClass();
		}
		if (type instanceof WildcardType wildcard) {
			Type[] upper = wildcard.getUpperBounds();
			return upper.length > 0 ? rawClass(upper[0]) : Object.class;
		}
		if (type instanceof TypeVariable<?> variable) {
			Type[] bounds = variable.getBounds();
			return bounds.length > 0 ? rawClass(bounds[0]) : Object.class;
		}
		return Object.class;
	}

	private static IllegalArgumentException mismatch(Class<?> target, Object raw) {
		return new IllegalArgumentException("Expected '" + target.getName() + "', got '"
			+ raw.getClass().getName() + "'.");
	}
}