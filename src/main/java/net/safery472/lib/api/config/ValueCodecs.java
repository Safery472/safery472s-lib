// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves codec classes declared by {@link ValueCodec} into shared instances.
 *
 * <p>Codecs are expected to be stateless and are cached per class. The
 * default codec classes resolve to {@code null}: the binder treats that as
 * "no custom codec" and uses its built-in defaults, so the defaults never
 * need to be instantiated through this path.</p>
 */
public final class ValueCodecs {
	/** Cache of instantiated codecs, keyed by the codec class. */
	private static final Map<Class<?>, Object> CACHE = new ConcurrentHashMap<>();

	private ValueCodecs() {}

	/** Resolves the deserializer declared by the annotation, or {@code null} for the default. */
	public static ValueDeserializer<?> deserializerOf(ValueCodec codec) {
		return instantiate(codec.deserializer(), DefaultDeserializer.class);
	}

	/** Resolves the serializer declared by the annotation, or {@code null} for the default. */
	public static ValueSerializer<?> serializerOf(ValueCodec codec) {
		return instantiate(codec.serializer(), DefaultSerializer.class);
	}

	/**
	 * Instantiates and caches a codec class.
	 *
	 * @return {@code null} when the annotation still points at the default
	 *         class, signalling "use the binder's default implementation"
	 */
	@SuppressWarnings("unchecked")
	private static <T> T instantiate(Class<? extends T> type, Class<? extends T> defaultType) {
		// Default codec classes resolve to null on purpose: the binder falls back to
		// DefaultSerializer.INSTANCE / DefaultDeserializer.INSTANCE, so the defaults
		// never need to be constructed reflectively (their constructors are private).
		if (type == null || type == defaultType) return null;
		return (T) CACHE.computeIfAbsent(type, t -> {
			try {
				return t.getDeclaredConstructor().newInstance();
			}
			catch (ReflectiveOperationException exception) {
				throw new IllegalStateException("Cannot instantiate codec '" + t.getName() + "'.", exception);
			}
		});
	}
}