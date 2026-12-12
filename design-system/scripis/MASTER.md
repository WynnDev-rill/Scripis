# Scripis design system

The UI UX Pro Max mobile utility query informed the minimal hierarchy and accessibility rules. Scripis uses the Android system sans-serif and Jetpack Compose Material 3 controls with an original ink, mint, and plum palette.

| Role | Color |
| --- | --- |
| App background | `#121214` |
| Surface | `#252527` |
| Main text | `#F3F6FF` |
| Secondary text | `#C1BFC6` |
| Action and success text | `#9CF3CE` |
| Error and delete text | `#FFA9B1` |
| Border | `#414144` |
| Script card gradient | Stable accent per script → `#253654` → `#10565C` |

- Keep Script and Pengaturan at the bottom. Use the mint pill for the selected destination and primary actions.
- Present the ZIP name and Siap pakai status in each card. Keep actions available via the accessible overflow button and long press.
- Preserve at least 48 dp touch targets, readable contrast for all text, system insets, and scrollable content. Use persistent text to report results and color to reinforce them.
- Use Android's document picker, permission flows, and confirmation dialogs. Check compact widths, larger system text, and TalkBack labels when changing the UI.

The bottom Script tab pairs a list icon with its single label. Use Material icons for search and import. Keep search and filter state across tab changes where applicable. The two tabs slide and fade, and the selection indicator follows with a spring. Background motion is optional and respects disabled system animations.

Use neutral graphite surfaces and compact icon rows for settings and bottom sheets. Keep backup actions under Pengelola penyimpanan. Scope update feedback to the version row. Secondary pages use a back arrow and hide the tab bar. Pure black mode suppresses the animated background.
