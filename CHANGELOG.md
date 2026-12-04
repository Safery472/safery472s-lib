# Changelog

All notable changes to this project are documented in this file.

The format is based on Keep a Changelog, and this project adheres to
Semantic Versioning.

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

[Unreleased]: https://github.com/Safery472/safery472s-lib/compare/HEAD
[0.1.0]: https://github.com/Safery472/safery472s-lib/releases/tag/v0.1.0