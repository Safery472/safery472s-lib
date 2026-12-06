// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config;

import java.lang.reflect.Array;
import java.time.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Default {@link ValueSerializer} used when a field has no custom codec.
 *
 * <p>Normalizes in-memory values to TOML-storable types:</p>
 * <ul>
 *   <li>{@link Byte}/{@link Short}/{@link Integer} → {@link Long},
 *       {@link Float} → {@link Double};</li>
 *   <li>{@link Character} → {@link String}, {@link Enum} → {@link Enum#name()};</li>
 *   <li>{@link OffsetDateTime}/{@link LocalDateTime}/{@link LocalDate}/{@link LocalTime}
 *       pass through; {@link ZonedDateTime} → {@link OffsetDateTime};
 *       {@link Instant} → {@link OffsetDateTime} at UTC;</li>
 *   <li>Java arrays and {@link List}s → {@link List}, recursively normalized;</li>
 *   <li>{@link Map}s with {@link String} keys → inline table, recursively normalized.</li>
 * </ul>
 *
 * <p>Anything else fails fast, so a missing codec surfaces as a clear error
 * instead of an opaque failure inside the TOML writer.</p>
 *
 * <p>This class is stateless; {@link #INSTANCE} is the shared instance used by
 * the binder when a field declares no custom codec.</p>
 */
public final class DefaultSerializer implements ValueSerializer<Object> {
	/** Shared stateless instance; safe to reuse across fields. */
	public static final DefaultSerializer INSTANCE = new DefaultSerializer();

	/** Use {@link #INSTANCE}; the binder never constructs this class reflectively. */
	private DefaultSerializer() {}

	@Override
	public Object serialize(Object raw) {
		// numbers: TOML only has 64-bit integer and double
		if (raw instanceof Byte || raw instanceof Short || raw instanceof Integer) {
			return ((Number) raw).longValue();
		}
		if (raw instanceof Long) return raw;
		if (raw instanceof Float value) return value.doubleValue();
		if (raw instanceof Double) return raw;

		// scalars with a direct TOML representation
		if (raw instanceof Boolean) return raw;
		if (raw instanceof Character value) return value.toString();
		if (raw instanceof String) return raw;
		if (raw instanceof Enum<?> value) return value.name();

		// java.time: TOML has four date-time types, all offset/local based
		if (raw instanceof OffsetDateTime
			|| raw instanceof LocalDateTime
			|| raw instanceof LocalDate
			|| raw instanceof LocalTime) {
			return raw;
		}
		if (raw instanceof ZonedDateTime value) return value.toOffsetDateTime();
		if (raw instanceof Instant value) return value.atOffset(ZoneOffset.UTC);

		// containers: arrays and lists become TOML arrays, maps become inline tables
		if (raw.getClass().isArray()) {
			int length = Array.getLength(raw);
			List<Object> normalized = new ArrayList<>(length);
			for (int i = 0; i < length; i++) {
				// each element is still raw at this point, normalize it recursively
				normalized.add(serialize(Array.get(raw, i)));
			}
			return normalized;
		}
		if (raw instanceof List<?> list) {
			List<Object> normalized = new ArrayList<>(list.size());
			for (Object element : list) {
				if (element == null) {
					throw new IllegalArgumentException("TOML arrays cannot contain null elements.");
				}
				normalized.add(serialize(element));
			}
			return normalized;
		}
		if (raw instanceof Map<?, ?> value) {
			Map<String, Object> normalized = new LinkedHashMap<>(value.size());
			for (Map.Entry<?, ?> entry : value.entrySet()) {
				if (!(entry.getKey() instanceof String key)) {
					Object invalid = entry.getKey();
					throw new IllegalArgumentException(
						"TOML table keys must be strings, got '"
							+ (invalid == null ? "null" : invalid.getClass().getName()) + "'.");
				}
				normalized.put(key, serialize(entry.getValue()));
			}
			return normalized;
		}
		throw new IllegalArgumentException(
			"Unsupported config type: '" + raw.getClass().getName() + "'.");
	}
}