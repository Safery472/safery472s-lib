// Copyright 2026 Safery472
// SPDX-License-Identifier: Apache-2.0

/**
 * Reflection-based TOML configuration binding.
 *
 * <p>Configuration classes extend {@link ConfigSection}
 * and declare their values as ordinary fields. Fields are bound by name: a
 * field named {@code port} maps to the TOML key {@code port}, a field whose
 * type is itself a {@code ConfigSection} maps to a sub-table, a
 * {@code List<SomeSection>} field maps to an array of tables, and a
 * {@code Map<String, SomeSection>} field maps to a set of named child
 * sub-tables. The binder walks the class hierarchy, so inherited fields are
 * supported.</p>
 *
 * <p>File-backed roots extend {@link Config},
 * which adds a {@link Path}, a
 * {@link Logger} and an explicit lifecycle
 * ({@code init}/{@code load}/{@code refresh}/{@code save}). Several roots can be
 * grouped and driven together through
 * {@link ConfigManager}.</p>
 *
 * <h2>Field annotations</h2>
 * <ul>
 *   <li>{@link Comment} — TOML comment lines
 *       emitted before the entry on write.</li>
 *   <li>{@link Ignore} — excludes the field from
 *       binding entirely.</li>
 *   <li>{@link ValueCodec} — declares custom
 *       serialization/deserialization for a scalar field.</li>
 * </ul>
 *
 * <h2>Codecs</h2>
 * <p>Scalar fields are converted through
 * {@link ValueSerializer} (on write) and
 * {@link ValueDeserializer} (on read). Fields
 * without a codec fall back to
 * {@link DefaultSerializer} and
 * {@link DefaultDeserializer}, which cover
 * primitives and their boxes, {@code String}, {@code Character}, enums, the
 * four TOML date-time types plus {@code ZonedDateTime}/{@code Instant}, Java
 * arrays, {@code List} and {@code Map}. Nested sections, section lists and
 * section maps are handled structurally and never go through a codec.</p>
 *
 * <p>{@code List} and {@code Map} element types are resolved from the declared
 * generic type, so {@code List<Integer>} and {@code Map<String, Duration>}
 * produce the declared element type instead of a raw TOML value.
 * {@code List<? extends SomeSection>} and other wildcards are not recognized
 * as array tables or section maps and fall through to codec handling.
 * Codec implementations must be stateless and thread-safe — instances are
 * cached and shared across fields by
 * {@link ValueCodecs}.</p>
 *
 * <h2>Validation</h2>
 * <p>{@link ConfigSection#validate()} runs after
 * every load and before every save, giving subclasses a hook to repair or
 * reject values that survived parsing.</p>
 */
package net.safery472.lib.api.config;

import org.slf4j.Logger;

import java.nio.file.Path;

/*
 * //// Unsolicited advice ////
 *   A config file is a contract with your future self,
 * who will have forgotten everything and will be very tired.
 * Write comments. Pick obvious names.
 *   Do not put secrets in here. Future-you will not read the docs,
 * but future-you will read the file.
 */