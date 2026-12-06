// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config.internal;

import net.safery472.lib.api.config.ValueDeserializer;
import net.safery472.lib.api.config.ValueSerializer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * Derives a codec pair for classes that follow the common
 * {@code toString} / static string-factory convention.
 *
 * <p>Serialization always goes through {@link Object#toString()}. For
 * deserialization the following sources are tried in order, and the first
 * one that exists and is usable wins:</p>
 * <ol>
 *   <li>a public static {@code fromString(String)}, {@code of(String)},
 *       {@code parse(String)} or {@code tryParse(String)} method that
 *       returns the declaring type or a subtype;</li>
 *   <li>a public {@code (String)} constructor.</li>
 * </ol>
 *
 * <p>This class is intentionally opt-in. It is not applied automatically to
 * every field, because a class having a string constructor does not mean
 * the string form is a stable config representation. {@link BuiltinCodecs}
 * is where the Minecraft and Java types that are safe to round-trip through
 * a string opt in.</p>
 */
public final class AutoCodec {
	/** Static factory method names probed in order. */
	private static final String[] FACTORY_NAMES = {"fromString", "of", "parse", "tryParse"};

	private AutoCodec() {}

	/**
	 * Builds a codec pair for {@code type}, or {@code null} when the type has
	 * neither a usable static factory nor a {@code (String)} constructor.
	 */
	@Nullable
	public static CodecPair create(@NotNull Class<?> type) {
		ValueDeserializer<?> deserializer = createDeserializer(type);
		if (deserializer == null) return null;
		return new CodecPair(createSerializer(), deserializer);
	}

	/** Serializer that calls {@link Object#toString()}. */
	@SuppressWarnings("unchecked")
	private static ValueSerializer<?> createSerializer() {
		return (ValueSerializer<Object>) Object::toString;
	}

	@Nullable
	private static ValueDeserializer<?> createDeserializer(Class<?> type) {
		Method factory = findFactory(type);
		if (factory != null) return new FactoryDeserializer(type, factory);

		Constructor<?> constructor = findConstructor(type);
		if (constructor != null) return new ConstructorDeserializer(type, constructor);

		return null;
	}

	@Nullable
	private static Method findFactory(Class<?> type) {
		for (String name : FACTORY_NAMES) {
			try {
				Method method = type.getMethod(name, String.class);
				if (!Modifier.isStatic(method.getModifiers())) continue;
				if (!type.isAssignableFrom(method.getReturnType())) continue;
				return method;
			}
			catch (NoSuchMethodException ignored) {
				// try the next name
			}
		}
		return null;
	}

	@Nullable
	private static Constructor<?> findConstructor(Class<?> type) {
		try {
			return type.getConstructor(String.class);
		}
		catch (NoSuchMethodException ignored) {
			return null;
		}
	}

	/** Codec pair produced by {@link #create}. */
	public record CodecPair(@NotNull ValueSerializer<?> serializer,
	                        @NotNull ValueDeserializer<?> deserializer) {}

	private record FactoryDeserializer(Class<?> type, Method factory) implements ValueDeserializer<Object> {
		@Override
		public Object deserialize(Object raw, java.lang.reflect.Type ignored) {
			try {
				return factory.invoke(null, raw.toString());
			}
			catch (InvocationTargetException exception) {
				throw new IllegalArgumentException(
					"Cannot deserialize '" + raw + "' as " + type.getSimpleName() + " via "
						+ factory.getName() + "().", exception.getCause());
			}
			catch (IllegalAccessException exception) {
				throw new IllegalStateException("Cannot invoke " + factory + ".", exception);
			}
		}
	}

	private record ConstructorDeserializer(Class<?> type, Constructor<?> constructor)
		implements ValueDeserializer<Object> {
		@Override
		public Object deserialize(Object raw, java.lang.reflect.Type ignored) {
			try {
				return constructor.newInstance(raw.toString());
			}
			catch (InvocationTargetException exception) {
				throw new IllegalArgumentException(
					"Cannot deserialize '" + raw + "' as " + type.getSimpleName()
						+ " via (String) constructor.", exception.getCause());
			}
			catch (ReflectiveOperationException exception) {
				throw new IllegalStateException("Cannot invoke " + constructor + ".", exception);
			}
		}
	}
}