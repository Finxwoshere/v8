# VantaClient 1.4 (Fabric, Minecraft 1.21.11) - client-side only

Build: push to GitHub, run the "build" Actions workflow, download the `vantaclient-jar` artifact (not the -sources jar),
put the jar in `.minecraft/mods` with Fabric API.

Keys (all rebindable in the menu - open a module, click its "Keybind" row, press a key; right-click clears):
Menu = Right Shift, Freecam = F6, Freelook = Left Alt (hold), Zoom = C (hold), Waypoints = B, Gun inspect = V.

## 1.4
- Freecam is instant by default (smoothing is optional); idle FOV is never touched; HUD parts are crash-isolated.
- Freelook looks around without turning the character; releasing returns the view; optional "camera goes through blocks".
- HUD elements can be dragged while chat is open.
- Inter font, whole-pixel menu scaling, colour themes + accent studio, Compact/Detailed menu layout (Settings > Client).
- 15 visual modules, gun cosmetics (original models/sounds), Spotify hover controls, click-to-seek, lyric line counts and
  word-by-word highlighting (Spotify controls need Premium and a one-time reconnect).
- Emergency button: Settings > Client > "Reset camera, zoom & sensitivity".
