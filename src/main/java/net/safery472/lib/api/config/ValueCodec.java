// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

package net.safery472.lib.api.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declares custom codecs for a scalar config field.
 *
 * <p>Either side may be left at its default, in which case the binder falls
 * back to {@link DefaultSerializer}/{@link DefaultDeserializer} for that
 * direction. Nested {@code ConfigSection} fields ignore this annotation;
 * codecs only apply to scalar values.</p>
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface ValueCodec {
	/** Deserializer used when reading the field. */
	Class<? extends ValueDeserializer<?>> deserializer() default DefaultDeserializer.class;

	/** Serializer used when writing the field. */
	Class<? extends ValueSerializer<?>> serializer() default DefaultSerializer.class;
}