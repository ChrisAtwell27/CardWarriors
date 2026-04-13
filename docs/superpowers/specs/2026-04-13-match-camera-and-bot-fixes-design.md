# Match camera + bot joining fixes

**Date:** 2026-04-13
**Status:** Approved (pending written-spec review)
**Scope:** Bug fixes and framing tweaks to the existing playmat match system. No new features.

## Problem statement

Three issues in the current Card Wars playmat implementation:

1. **Bot never joins.** After a player right-clicks a playmat and is seated, right-clicking the mat again (which is supposed to add a bot to the empty side) does not result in the bot joining and the match starting.
2. **Camera lock is a one-way trip.** Once a player is seated and `ClientCameraHandler` has locked the camera, the player has no way to leave the match. The handler only releases the lock when `phase == ENDED` or the player is no longer in `match.players` — neither is reachable during an active match.
3. **Camera framing is too loose.** The current framing (`OVERLOOK_HEIGHT=1.8`, `OVERLOOK_BACK=1.4`, aim at mat center) produces a ~43° downward pitch from ~2 blocks away that does not make the 1×1 mat the dominant visual element, and leaves no screen real estate carved out for a card-hand HUD overlay.

The target framing is modeled on the Adventure Time *Card Wars* game: a moderately tilted, close view where the board occupies roughly the upper 65% of the screen and the bottom ~35% is reserved for the hand HUD.

## Non-goals

- Implementing the hand HUD overlay itself. This spec only ensures the camera leaves room for it.
- Changing bot AI, match rules, card definitions, or networking protocol beyond what is required for the three fixes.
- Replacing the camera-lock mechanism with vehicle-mounting or any other approach. The existing forced-pose tick-based lock stays.
- Adding a forfeit/resign flow. Exiting the lock mid-match is "step away," not "leave the match."

## Fix 1 — Bot joining via explicit packet

### Root cause

[`ClientInputHandler.onRightClickBlock`](../../../src/main/java/com/cardwars/client/ClientInputHandler.java) returns early during `MatchPhase.WAITING` without canceling the event, relying on vanilla interaction to reach [`PlaymatBlock.use`](../../../src/main/java/com/cardwars/block/PlaymatBlock.java) on the server, which then calls `PlaymatBlockEntity.onRightClick` → `addBot()`.

In practice, once the first click seats the player, the camera handler begins force-setting position and rotation every tick. The player's hitbox ends up positioned such that subsequent right-click raytraces are unreliable against the 1-pixel-tall mat block, and the server never receives the second `use` call.

### Fix

Bypass the raytrace entirely for the "add bot" action. When a seated player right-clicks any block while their match is in `WAITING`, the client sends an explicit `AddBotPacket` to the server for that mat position. The packet handler already exists and is correct — it just needs to be invoked reliably.

### Changes

- **`ClientInputHandler.onRightClickBlock`**: When `state.phase() == WAITING` and `state.sideOf(player.getUUID()) != null`, cancel the event and send `AddBotPacket(pos)` for the seated mat position (tracked in `ClientCameraHandler.seatedMat` or re-derived from the sync state). Still return before the PLAYING-phase logic runs.
- No server-side changes. `AddBotPacket.handle` and `PlaymatBlockEntity.addBot()` are already correct.

### Rationale for not "fixing the raytrace"

Moving the player's hitbox or shrinking the force-set to avoid intersecting the mat block would be fragile — any future camera tweak could re-break it. An explicit packet for an explicit user intent ("I am seated and I want a bot") is simpler and more robust.

## Fix 2 — Sneak to exit camera lock without forfeit

### Behavior

While `seatedMat != null`:

- If the player holds sneak (default: Shift) for **5 consecutive client ticks** (~250 ms), the client releases the camera lock: `seatedMat = null`, position/rotation stop being force-set, the player can walk away.
- The server-side match state is unchanged. The player is still in `match.players` on their side, the match continues, the bot (if present) keeps playing, turns still advance.
- A `manuallyExited` flag is set on the client so that the next `notifyStateSync` call does not immediately re-seat the player (which would otherwise happen because `sideOf != null`).
- The player can re-seat by right-clicking the mat. Re-seating clears `manuallyExited` and restores the forced pose. Re-seating goes through the existing `onRightClickBlock` → server `use` path when `phase == PLAYING` and the player is already seated; for that case we add a small client-side shortcut: if the player right-clicks their own mat while `manuallyExited` is true, clear the flag and let `notifyStateSync`'s re-seat logic (or a direct re-seat call) take over.

### Why 5 ticks and not instant

An instant exit on sneak press would fire whenever the player happens to hold shift for any other reason (e.g. the keybind is shared with something else, or they crouch-walked up to the mat and the press lingered). A short hold is a small friction that prevents accidental exits without being annoying.

### Changes

- **`ClientCameraHandler`**: Add `sneakTicks` counter and `manuallyExited` flag. In `onClientTick`, increment `sneakTicks` while `mc.options.keyShift.isDown()` and `seatedMat != null`; when `sneakTicks >= 5`, set `manuallyExited = true`, clear `seatedMat`, and return without force-setting pose. Reset `sneakTicks` to 0 whenever the key is released or `seatedMat` becomes null.
- **`ClientCameraHandler.notifyStateSync`**: If `manuallyExited` is true, do not re-seat even when the player still has a side — just update any non-pose state and return. `manuallyExited` is cleared either when the player explicitly re-seats (see below) or when the player's side becomes `null` on the server (i.e. the match ended and they were cleared).
- **`ClientInputHandler.onRightClickBlock`**: When the player right-clicks their own mat and `ClientCameraHandler.isManuallyExited()` is true, call `ClientCameraHandler.reseat(pos)` which clears `manuallyExited` and runs the same pose-set logic that `notifyStateSync` does.

### What this deliberately does NOT do

- Does not notify the server. The server has no concept of "temporarily stepped away" — the match behaves exactly as if the player is still at the mat. If the opponent (or bot) wins while the player is away, the normal `phase == ENDED` path will clean up.
- Does not prevent right-clicking the mat while manually exited from seating in the opposite direction. The existing `onRightClick` server logic already no-ops for a player who already has a side.

## Fix 3 — Camera framing

### Target

Match the reference screenshot: moderately tilted view (not top-down, not eye-level), mat fills ~65% of vertical screen space starting from the top, bottom ~35% is floor (and thus occluded/ignored by the hand HUD overlay).

### Geometry

- `OVERLOOK_HEIGHT = 1.0` (camera 1.0 block above the mat's top surface)
- `OVERLOOK_BACK = 0.7` (player position: 0.7 blocks back from the near edge of the mat, i.e. 1.2 blocks from the mat center)
- **Aim point change:** aim the pose at the mat's **far edge** `(cx, cy, cz ± 0.5)` — not the mat center. This pushes the mat upward on screen at any given pitch, which is what puts the bottom ~35% of the screen below the board.

### Resulting numbers

- `horizDist = 1.2 + 0.5 = 1.7` (player center to far-edge aim point, horizontal)
- `dy = 1.0` (camera above aim point)
- `pitch = atan2(1.0, 1.7) ≈ 30.5°` downward
- At Minecraft's default 70° FOV, the 1-block-wide mat spans `2 * atan(0.5 / 1.2) ≈ 45.2°`, roughly 64% of the screen width

### Changes

- **`ClientCameraHandler`** constants: `OVERLOOK_HEIGHT = 1.0`, `OVERLOOK_BACK = 0.7`.
- **`ClientCameraHandler.computePose`**: change the `horizDist`/`dy` calculation to aim at `cz ± 0.5` (far edge in the BLUE/CORN direction) instead of `cz`. Specifically, for BLUE the aim Z is `cz + 0.5` and for CORN it is `cz - 0.5`. `horizDist` becomes the distance from `backZ` to that far-edge Z.

### Why not override FOV

The alternative approach — keep the current distances and set a narrower `CameraType` FOV while seated — would produce the same framing but add a new event subscription (`FOVModifierEvent` or `ComputeFovModifierEvent`) and an FOV-transition moment that might feel jarring. A fixed pose + fixed default FOV is simpler and the framing math is self-contained.

## Files touched

- `src/main/java/com/cardwars/client/ClientCameraHandler.java` — constants, `computePose`, `onClientTick`, `notifyStateSync`, new `reseat`/`isManuallyExited` helpers
- `src/main/java/com/cardwars/client/ClientInputHandler.java` — WAITING-phase bot packet send, manually-exited re-seat shortcut

No changes to: `PlaymatBlock`, `PlaymatBlockEntity`, `MatchState`, `AddBotPacket`, `ModNetwork`.

## Testing plan

Because this is a Forge client mod, verification happens in the running game. The golden paths to test manually in `runClient`:

1. **Bot joining (Fix 1):** Place a playmat, right-click it (seated on one side), right-click again while seated. Expected: bot joins the opposite side and the match transitions to `PLAYING`, initial hands/AP are visible in the sync state.
2. **Exit lock (Fix 2):** While seated in an active match, hold sneak. Expected: after ~250 ms the camera unlocks, the player can walk away from the mat, and the match keeps running on the server (the bot still takes its turns). Right-click the mat again. Expected: player re-seats, camera re-locks to the pose.
3. **Camera framing (Fix 3):** Seat on BLUE side. Expected: mat is centered and occupies the upper ~2/3 of the screen, with a clear strip of floor visible at the bottom. Repeat on CORN side; framing is mirrored.
4. **Regression check:** After match ends (one side reaches 0 HP), verify `seatedMat` clears and the player can move freely.

## Risks / open questions

- **Sneak conflict:** If the player has remapped sneak to a non-default key, `mc.options.keyShift.isDown()` still checks the bound key, so this is fine. No action needed.
- **Client-only state for `manuallyExited`:** If the player disconnects and reconnects while manually exited, they will be re-seated on the next sync. Acceptable — "step away" is explicitly a per-session, client-only concept.
- **Multi-mat same-chunk edge case:** `seatedMat` is a single field. A player can only be seated at one mat at a time, and the existing code already assumes this. No change.
