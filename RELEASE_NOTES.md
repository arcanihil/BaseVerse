## BaseVerse v0.3.11

- Fixed `HighMagicCircleRenderer` vertex winding on sacred geometry stars and rune notches (now facing `+Y` cleanly alongside concentric rings, hugging the ground at `y = 0.02`).
- Rebalanced all perks across Body and Magic trees:
  - Root limit perks (`*_limit`) now grant `+15%` max exhaustion (`100 -> 115`) instead of `+1%`.
  - Magic Essence Endurance nodes (`res1`/`res2`/`res3`) now grant `+5`/`+10`/`+15` max exhaustion instead of `+1`/`+2`/`+3`.
  - Buffed core Body perks (`body_sprint`, `body_jump`, `body_mining`, `body_combat`, `body_dash`).
- Expanded the Body skill tree with 6 new perks (replacing placeholders):
  - `body_wind_step` (max 2): `+10%` water speed & `-25%` Dash cooldown per rank.
  - `body_feather_landing` (max 2): `+2.5` safe fall & `-20%` fall damage per rank.
  - `body_second_wind` (max 1): `+35%` Body exhaustion recovery rate.
  - `body_iron_skin` (max 3): `+1.5` armor & `+0.5` armor toughness per rank.
  - `body_titans_grip` (max 2): `+0.5` interaction reach & `+15%` knockback resistance per rank.
  - `body_bloodlust` (max 2): mob kills heal `+1.5 HP` & recover `4.0` Body exhaustion per rank.
- Added 3 tiers of Curios Training Weights (`iron_weights`, `obsidian_weights`, `netherite_weights`) for the `bracelet` slot (`+25%` / `+50%` / `+100%` Body XP from sprinting, jumping, and combat with `-4%` / `-7%` / `-10%` movement speed penalty).
