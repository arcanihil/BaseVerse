## BaseVerse v0.3.13

- High Magic Circles now require the player to have held an item in their hand at least once before conjuring it:
  - Added `heldItems` memory to `LifeStatsData` (persisted and synced to client), automatically recorded when holding any item in main hand or offhand.
  - Filtered `HighMagicCircleScreen` catalog to only display previously held items (with an empty-state hint), and enforced the check server-side in `HighMagicCircleBlockEntity.startCraft`.
