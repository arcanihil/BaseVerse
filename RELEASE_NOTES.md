## BaseVerse v0.3.14

- Cleaned up remaining IDE/compiler warnings:
  - Removed unused `tier` field in `HighMagicCircleScreen` and unused `Items` import in `ModItems`.
  - Replaced deprecated `StringRepresentable.EnumCodec` with `Codec<Foundation>` in `Foundation`.
  - Replaced deprecated `BlockStateBase.isSolid()` with `Blocks.SNOW.defaultBlockState().canSurvive(...)` in `HighMagicManager`.
