# Changelog

All notable changes to this project are documented in this file.

The format is based on Keep a Changelog, and this project adheres to
Semantic Versioning.

## [0.1.1] - 2026-12-06

### Added

- `CodecRegistry`: type-directed codec lookup with two directions. Reads
  resolve the declared field type (exact match, otherwise a chain of
  registered subtypes tried most-specific first); writes resolve the runtime
  value's class and walk its superclasses and interfaces breadth-first.
  `registerExact` keeps permissive codecs out of the read chain so they do
  not shadow more specific candidates.
- `AutoCodec`: opt-in helper that derives a codec pair from `toString()`
  plus a static `fromString` / `of` / `parse` / `tryParse(String)` method
  or a `(String)` constructor.
- Built-in codecs for `UUID`, `Path`, `Pattern` (chain participants:
  `UUID`; exact-only: `Path`, `Pattern`) and, when the Minecraft classes
  are on the classpath, `Vec3d`, `Identifier` (chain participants, `Vec3d`
  registered first so a comma-separated number triple resolves to `Vec3d`
  before the more permissive `Identifier` grammar) and `BlockPos`, `Text`
  (exact-only). Minecraft entries target Yarn mappings for 1.21.1 and are
  registered reflectively so the config classes stay loadable outside a
  Minecraft runtime.
- `ConfigSection.toMap()`: plain-map snapshot of the current values with
  nested sections, section lists and section maps flattened.
- `Map<String, SomeSection>` fields bind as named child sub-tables
  (`[key.child]`). The scanner recognizes the shape, the field reports
  `Kind.SECTION_MAP` with a `mapValueType()` accessor, and the binder
  writes each entry as a child table while reusing existing section
  instances on read, mirroring the single-section behavior.

### Fixed

- `List<SomeSection>` fields now actually bind as TOML arrays of tables.
  `ConfigFieldScanner` recognized the shape and `ConfigField` exposed the
  element type since 0.1.0, but `TomlBinder` had no matching branch, so
  writing such a field failed with `Unsupported config type` and reading
  silently skipped it. Write now flattens each element into a plain map
  and sets the resulting list, and read walks the array, reusing an
  existing element instance when its type still matches the declared
  element type and creating a fresh one otherwise.
- A field declared as `Object` now receives the TOML value: a string is
  resolved through the codec chain (UUID → Vec3d → Identifier) and falls
  back to `String`, while non-string values are returned unchanged.
  Previously such a field failed with `Unsupported config type:
  'java.lang.Object'`, which made the subtype-chain dispatch unusable from
  the one declared type that benefits from it the most.
- `DefaultSerializer` no longer throws `NullPointerException` when a map
  contains a `null` key; it now raises the same `IllegalArgumentException`
  it uses for non-string keys.

### Changed

- `ConfigFieldScanner` recognizes any `List` subtype (not just `List`
  itself) as a candidate for section-list binding, and `ConfigField`'s
  `elementType()` / `mapValueType()` guard against generic shapes with the
  wrong number of type arguments.
- The public `package-info` no longer claims that `List` and `Map` elements
  are bound as raw TOML values; `DefaultDeserializer` has resolved declared
  generic arguments for a while, and the note was stale. The documented
  unsupported case is now limited to wildcard element types such as
  `List<? extends SomeSection>`, which fall through to codec handling. The
  note on `Object` fields now describes the registry chain rather than a
  blanket exclusion.
- `ConfigSection`'s static initializer narrows its catch from `Throwable`
  to `Exception | LinkageError`, so `ThreadDeath` and `OutOfMemoryError`
  are no longer swallowed while reflection failures and missing classes
  (the cases the guard exists for) still are.

## [0.1.0] - 2026-12-04

### Added

- Introduced a reflection-based TOML configuration binding layer that maps
  `ConfigSection` fields to and from TOML tables.
- Added `ConfigSection` / `Config`: a section base class and a file-backed
  root with an explicit `init/load/refresh/save` lifecycle.
- Added `ConfigManager`: a registry that fans lifecycle calls out to
  registered roots and reports the configs that failed.
- Added `TomlBinder`: iterative write/read traversal using an explicit stack;
  the entry prefix is resolved once so field keys stay relative to the table
  being visited.
- Added `ValueCodec` / `ValueSerializer` / `ValueDeserializer`: per-field
  codec hooks. `ValueDeserializer` takes a `java.lang.reflect.Type` so
  generic arguments reach the codec.
- Added `DefaultSerializer` / `DefaultDeserializer`: stateless singleton
  fallback codecs covering primitives and boxes, `String`, `Character`,
  `Enum`, `java.time` types, Java arrays, `List`, and `Map`; used whenever a
  field declares no custom codec. `DefaultDeserializer` recurses through
  `List<T>`, `Map<String, V>` and array components, so declared element
  types are restored instead of returning raw TOML values.
- Added array table support: a `List<SomeSection>` field maps to a TOML
  array of tables on both write and read.
- Added unknown-key reporting: `ConfigSection.readFrom` returns the dotted
  paths of keys present in the source but not bound to any field, and
  `Config.load` logs each as a warning. Unknown keys do not fail the load
  and are preserved by the next save.
- Added `@Comment` / `@Ignore`: field-level TOML comments and opt-out.
- Added atomic save: values are written to a sibling `.tmp` file and moved
  into place with `ATOMIC_MOVE`, falling back to a plain replace where
  atomic moves are unsupported.
- Added `ConfigValidationException` and made `Config.save` / `Config.load`
  report success or failure through their `boolean` return value.
- Added Javadoc and `package-info` for both the public and internal packages.

### Notes

- The TOML layout produced by this release is the initial contract.
- Any earlier prototype was local only and was never committed, so there is
  no prior layout to migrate from.
- `List` and `Map` element types are resolved from the declared generic
  type, so `List<? extends SomeSection>` and similar wildcards are not
  recognized as array tables and fall through to codec handling.

[Unreleased]: https://github.com/Safery472/safery472s-lib/compare/v0.1.1...HEAD
[0.2.0]: https://github.com/Safery472/safery472s-lib/compare/v0.1.0...v0.1.1
[0.1.0]: https://github.com/Safery472/safery472s-lib/releases/tag/v0.1.0