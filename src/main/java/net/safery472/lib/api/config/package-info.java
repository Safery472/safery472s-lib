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
 * <p>Scalar fields resolve through three layers, in order:</p>
 * <ol>
 *   <li>a {@link ValueCodec} on the field;</li>
 *   <li>a codec registered in {@code CodecRegistry} for the declared type
 *       (or, on write, for the runtime value's type);</li>
 *   <li>{@link DefaultSerializer} / {@link DefaultDeserializer}.</li>
 * </ol>
 *
 * <p>Registry lookups differ by direction. Reads look up the declared field
 * type: an exact match wins, otherwise every registered type assignable to
 * the declared type is tried in chain order, most specific first. This is how
 * a field declared as {@code Object} or as a common interface can resolve a
 * TOML string to the first format that accepts it. Writes look up the runtime
 * value's class and walk its superclasses and interfaces breadth-first, so a
 * {@code Text} value held in an {@code Object} field still serializes through
 * the {@code Text} codec. {@code Object.class} is excluded from the read
 * chain; an {@code Object}-typed field falls through to the defaults so TOML
 * primitives are not claimed by a permissive parser.</p>
 *
 * <p>{@code CodecRegistry.register} adds a codec to both lookups.
 * {@code registerExact} adds a codec only to the exact-match lookup, for types
 * whose deserializer accepts almost any input ({@code Path}, {@code Pattern},
 * {@code Text}, {@code BlockPos}); such codecs stay out of the chain so they
 * do not shadow more specific candidates.</p>
 *
 * <p>Built-in entries cover {@code UUID}, {@code Path} and {@code Pattern},
 * plus {@code Identifier}, {@code Vec3d}, {@code BlockPos} and {@code Text}
 * when the Minecraft classes are on the classpath. {@code AutoCodec} derives a
 * codec pair from {@code toString()} plus a static string factory or a
 * {@code (String)} constructor for mods that want to opt a type in.</p>
 *
 * <p>Nested sections, section lists and section maps are handled
 * structurally and never go through a codec. {@code List} and {@code Map}
 * element types are resolved from the declared generic type. Wildcard element
 * types such as {@code List<? extends SomeSection>} are not recognized as
 * array tables or section maps and fall through to codec handling. Codec
 * implementations must be stateless and thread-safe; instances are cached and
 * shared across fields by {@link ValueCodecs} and the registry.</p>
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