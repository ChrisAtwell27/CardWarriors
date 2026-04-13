# Match Camera + Bot Joining Fixes — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fix the seated-player bot-join flow, add a sneak-to-exit unlock for the camera lock, and reframe the locked camera so the playmat dominates the upper portion of the screen.

**Architecture:** Client-only Forge mod changes to `ClientCameraHandler` and `ClientInputHandler`. No server changes. The existing `AddBotPacket` round-trip is re-used for the bot fix; the camera lock remains tick-forced but now has a client-side `manuallyExited` flag that suppresses forced pose until the player re-seats; `computePose` is retuned and its aim point moved to the mat's far edge.

**Tech Stack:** Minecraft Forge 1.20.x, Java 17, Gradle (ForgeGradle 6).

**Spec:** [`docs/superpowers/plans/../specs/2026-04-13-match-camera-and-bot-fixes-design.md`](../specs/2026-04-13-match-camera-and-bot-fixes-design.md)

**Testing note:** This codebase has no unit test suite — gameplay logic is validated by compilation + in-game runs via `./gradlew runClient`. Each task's verification step is either a compile check (`./gradlew compileJava`) or a manual in-game check. TDD-style failing tests are not applicable here; instead we rely on incremental compile-clean commits and an end-of-plan manual playthrough.

---

## File Map

- **Modify:** `src/main/java/com/cardwars/client/ClientCameraHandler.java`
  - New fields: `sneakTicks`, `manuallyExited`
  - New methods: `reseat(BlockPos)`, `isManuallyExited()`
  - Modified: constants `OVERLOOK_HEIGHT`/`OVERLOOK_BACK`, `computePose`, `onClientTick`, `notifyStateSync`
- **Modify:** `src/main/java/com/cardwars/client/ClientInputHandler.java`
  - `onRightClickBlock`: send `AddBotPacket` when seated player right-clicks a WAITING mat; re-seat when player right-clicks their mat while `manuallyExited`

No new files. No server-side changes. No packet protocol changes.

---

## Task 1: Camera framing — retune constants and aim point

**Files:**
- Modify: `src/main/java/com/cardwars/client/ClientCameraHandler.java:18-19` (constants)
- Modify: `src/main/java/com/cardwars/client/ClientCameraHandler.java:93-115` (`computePose`)

- [ ] **Step 1: Update the two overlook constants**

Replace lines 18–19 in `ClientCameraHandler.java`:

```java
    private static final double OVERLOOK_HEIGHT = 1.0;
    private static final double OVERLOOK_BACK = 0.7;
```

- [ ] **Step 2: Rewrite `computePose` to aim at the mat's far edge**

Replace the body of `computePose` (currently lines 93–115) with:

```java
    private static Pose computePose(BlockPos mat, PlayerSide side) {
        double cx = mat.getX() + 0.5;
        double cy = mat.getY() + MAT_TOP_Y;
        double cz = mat.getZ() + 0.5;

        double backZ;
        double aimZ;
        float yaw;
        if (side == PlayerSide.BLUE) {
            backZ = cz - 0.5 - OVERLOOK_BACK;
            aimZ = cz + 0.5;
            yaw = 0f;
        } else {
            backZ = cz + 0.5 + OVERLOOK_BACK;
            aimZ = cz - 0.5;
            yaw = 180f;
        }

        double camY = cy + OVERLOOK_HEIGHT;
        double dy = camY - cy;
        double horizDist = Math.abs(aimZ - backZ);
        float pitch = (float) Math.toDegrees(Math.atan2(dy, horizDist));

        double feetY = camY - EYE_HEIGHT;
        return new Pose(cx, feetY, backZ, yaw, pitch);
    }
```

Note: `dy` is still computed against `cy` (the mat top Y), not `aimZ`'s Y, because the aim point lies on the mat surface plane — its Y is `cy` by construction. `horizDist` is now the Z-distance from `backZ` to the far-edge Z, which is larger than before and makes pitch shallower at any given height.

- [ ] **Step 3: Verify compilation**

Run: `./gradlew compileJava`
Expected: `BUILD SUCCESSFUL`. No references to `OVERLOOK_HEIGHT`/`OVERLOOK_BACK` exist outside this file, so no cascading changes.

- [ ] **Step 4: Commit**

```bash
git add src/main/java/com/cardwars/client/ClientCameraHandler.java
git commit -m "Retune seated camera pose (closer, ~30deg pitch, aim at mat far edge)"
```

---

## Task 2: Add `manuallyExited` flag + sneak-to-exit logic

**Files:**
- Modify: `src/main/java/com/cardwars/client/ClientCameraHandler.java` (fields, `onClientTick`, `notifyStateSync`)

- [ ] **Step 1: Add the two new fields and the required import**

Add to the import block (near the top of the file, after the existing `net.minecraft.client.Minecraft` import):

```java
import net.minecraft.client.Options;
```

Below the existing `private static BlockPos seatedMat;` line (around line 23), add:

```java
    private static boolean manuallyExited = false;
    private static int sneakTicks = 0;
    private static final int SNEAK_TICKS_TO_EXIT = 5;
```

- [ ] **Step 2: Add the public helper `isManuallyExited()`**

Right below the existing `isSeated()` method:

```java
    public static boolean isManuallyExited() {
        return manuallyExited;
    }
```

- [ ] **Step 3: Update `notifyStateSync` to respect `manuallyExited`**

Replace the existing `notifyStateSync` method body with:

```java
    public static void notifyStateSync(BlockPos mat, MatchState state) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        PlayerSide side = state.sideOf(mc.player.getUUID());
        boolean hasSeat = side != null && state.phase() != MatchPhase.ENDED;

        if (!hasSeat) {
            if (mat.equals(seatedMat)) {
                seatedMat = null;
                sneakTicks = 0;
            }
            if (state.sideOf(mc.player.getUUID()) == null) {
                manuallyExited = false;
            }
            return;
        }

        if (manuallyExited) {
            return;
        }

        if (!mat.equals(seatedMat)) {
            seatedMat = mat;
            sneakTicks = 0;
            Pose pose = computePose(mat, side);
            mc.player.moveTo(pose.px, pose.py, pose.pz, pose.yaw, pose.pitch);
            mc.player.setDeltaMovement(Vec3.ZERO);
            mc.player.fallDistance = 0f;
        }
    }
```

Key differences from the original:
- When the player no longer has a seat (ended / removed), `sneakTicks` is cleared and `manuallyExited` is cleared *only* if their side is truly gone on the server. This prevents `manuallyExited` from silently persisting across unrelated syncs.
- When `manuallyExited == true`, we skip the re-seat branch entirely even though `hasSeat` is true.

- [ ] **Step 4: Update `onClientTick` to detect sneak-hold and exit**

Replace the existing `onClientTick` method body with:

```java
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (seatedMat == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        MatchState state = ClientMatchHolder.get(seatedMat);
        if (state == null) return;
        PlayerSide side = state.sideOf(mc.player.getUUID());
        if (side == null || state.phase() == MatchPhase.ENDED) {
            seatedMat = null;
            sneakTicks = 0;
            return;
        }

        Options opts = mc.options;
        if (opts != null && opts.keyShift.isDown()) {
            sneakTicks++;
            if (sneakTicks >= SNEAK_TICKS_TO_EXIT) {
                manuallyExited = true;
                seatedMat = null;
                sneakTicks = 0;
                return;
            }
        } else {
            sneakTicks = 0;
        }

        Pose pose = computePose(seatedMat, side);
        mc.player.setPos(pose.px, pose.py, pose.pz);
        mc.player.setYRot(pose.yaw);
        mc.player.setXRot(pose.pitch);
        mc.player.yRotO = pose.yaw;
        mc.player.xRotO = pose.pitch;
        mc.player.setYHeadRot(pose.yaw);
        mc.player.setDeltaMovement(Vec3.ZERO);
        mc.player.fallDistance = 0f;
    }
```

- [ ] **Step 5: Add a `reseat(BlockPos)` method for the re-seat shortcut**

Add at the bottom of the class, before the `Pose` record:

```java
    public static void reseat(BlockPos mat) {
        manuallyExited = false;
        sneakTicks = 0;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        MatchState state = ClientMatchHolder.get(mat);
        if (state == null) return;
        PlayerSide side = state.sideOf(mc.player.getUUID());
        if (side == null || state.phase() == MatchPhase.ENDED) return;
        seatedMat = mat;
        Pose pose = computePose(mat, side);
        mc.player.moveTo(pose.px, pose.py, pose.pz, pose.yaw, pose.pitch);
        mc.player.setDeltaMovement(Vec3.ZERO);
        mc.player.fallDistance = 0f;
    }
```

- [ ] **Step 6: Verify compilation**

Run: `./gradlew compileJava`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 7: Commit**

```bash
git add src/main/java/com/cardwars/client/ClientCameraHandler.java
git commit -m "Add sneak-hold to exit seated camera lock without forfeit"
```

---

## Task 3: Wire `ClientInputHandler` to send `AddBotPacket` and re-seat

**Files:**
- Modify: `src/main/java/com/cardwars/client/ClientInputHandler.java` (imports + `onRightClickBlock`)

- [ ] **Step 1: Add the required import**

Add to the import block:

```java
import com.cardwars.client.ClientCameraHandler;
import com.cardwars.network.AddBotPacket;
```

(The first may already effectively be importable as same-package; add the `AddBotPacket` import regardless. `ClientCameraHandler` is in the same package so no import is needed for it — skip that line if it would be a same-package import.)

- [ ] **Step 2: Update `onRightClickBlock` to handle WAITING + re-seat**

Replace the `onRightClickBlock` method body in `ClientInputHandler.java` (currently lines 52–112) with:

```java
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        if (!level.isClientSide) return;
        BlockPos pos = event.getPos();
        if (!(level.getBlockEntity(pos) instanceof PlaymatBlockEntity)) return;

        MatchState state = ClientMatchHolder.get(pos);
        if (state == null) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        UUID uuid = mc.player.getUUID();
        PlayerSide side = state.sideOf(uuid);

        if (ClientCameraHandler.isManuallyExited() && side != null
                && state.phase() != MatchPhase.ENDED) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            ClientCameraHandler.reseat(pos);
            return;
        }

        if (state.phase() == MatchPhase.WAITING) {
            if (side != null) {
                event.setCanceled(true);
                event.setCancellationResult(InteractionResult.SUCCESS);
                ModNetwork.CHANNEL.sendToServer(new AddBotPacket(pos));
            }
            return;
        }

        if (state.phase() != MatchPhase.PLAYING || side == null) return;

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);

        BlockHitResult hit = event.getHitVec();
        if (hit == null) return;
        Vec3 loc = hit.getLocation();
        double lx = loc.x - pos.getX();
        double lz = loc.z - pos.getZ();

        if (lx >= END_TURN_X_MIN && lx <= END_TURN_X_MAX
                && lz >= END_TURN_Z_MIN && lz <= END_TURN_Z_MAX) {
            if (state.currentTurn() == side) {
                ModNetwork.CHANNEL.sendToServer(new EndTurnPacket(pos));
            }
            return;
        }

        double handZMin = (side == PlayerSide.BLUE) ? BLUE_HAND_Z_MIN : CORN_HAND_Z_MIN;
        double handZMax = (side == PlayerSide.BLUE) ? BLUE_HAND_Z_MAX : CORN_HAND_Z_MAX;
        double laneZMin = (side == PlayerSide.BLUE) ? BLUE_LANE_Z_MIN : CORN_LANE_Z_MIN;
        double laneZMax = (side == PlayerSide.BLUE) ? BLUE_LANE_Z_MAX : CORN_LANE_Z_MAX;

        int handSize = state.hand(side).size();
        if (lz >= handZMin && lz <= handZMax && handSize > 0) {
            int idx = (int) Math.floor(lx * handSize);
            idx = Math.max(0, Math.min(handSize - 1, idx));
            selectedHand = (selectedHand == idx) ? -1 : idx;
            return;
        }

        if (lz >= laneZMin && lz <= laneZMax) {
            int laneIdx = (int) Math.floor(lx * MatchState.LANES);
            laneIdx = Math.max(0, Math.min(MatchState.LANES - 1, laneIdx));
            if (selectedHand >= 0 && selectedHand < state.hand(side).size()
                    && state.currentTurn() == side) {
                ModNetwork.CHANNEL.sendToServer(new PlayCardPacket(pos, selectedHand, laneIdx));
                selectedHand = -1;
            }
        }
    }
```

Key additions:
- **Re-seat shortcut (first new block):** If the player is manually exited and still has a side in a non-ended match, clicking their mat cancels the event, calls `ClientCameraHandler.reseat(pos)`, and returns. This runs *before* the WAITING and PLAYING branches so it applies in both phases.
- **Bot packet (WAITING branch):** If the player is already seated (`side != null`) and the match is waiting, cancel the event and send `AddBotPacket(pos)`. An unseated player in WAITING still falls through to the server-side vanilla `use` path that calls `onRightClick` → `seatPlayer`.

- [ ] **Step 3: Verify compilation**

Run: `./gradlew compileJava`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 4: Commit**

```bash
git add src/main/java/com/cardwars/client/ClientInputHandler.java
git commit -m "Send AddBotPacket on seated right-click; re-seat after manual exit"
```

---

## Task 4: End-to-end manual verification

**Files:** none. This task is purely manual in-game validation.

- [ ] **Step 1: Launch the dev client**

Run: `./gradlew runClient`
Expected: Minecraft opens to the Forge main menu. Load a creative world.

- [ ] **Step 2: Verify Fix 3 (camera framing)**

Place a playmat. Right-click it on the BLUE side (the half closer to you as you approach from negative Z).
Expected:
- Camera locks into position.
- The playmat occupies roughly the upper 60–70% of the screen.
- The bottom ~30% is floor/terrain.
- The view is tilted ~30° downward, mostly horizontal, not top-down.

Repeat from the CORN side on another mat (or break and re-place). The framing should be mirrored.

- [ ] **Step 3: Verify Fix 1 (bot joining)**

While still seated at the mat in WAITING phase, right-click the mat again.
Expected:
- A bot joins the opposite side.
- The match immediately transitions to PLAYING.
- The client receives a sync packet; hand cards, AP, HP appear in the in-game state (check via the block entity renderer).
- On subsequent turns when it is the bot's turn, the bot plays a card or ends its turn after ~1 second.

- [ ] **Step 4: Verify Fix 2 (sneak exit + re-seat)**

Hold Shift for ~half a second while seated.
Expected:
- After ~250 ms the camera unlocks.
- You can walk away from the mat using WASD.
- The match continues on the server — if it is the bot's turn, the bot still plays (you can see the lane state update if you come back).

Walk back to the mat and right-click it.
Expected:
- The camera re-locks to the seated pose for your side.
- No double-seat, no side swap.

- [ ] **Step 5: Verify regression path (match end)**

Let the bot or yourself win the match (reduce one player's HP to 0).
Expected:
- `phase` becomes ENDED.
- Camera unlocks automatically.
- You can walk away.
- Sneaking no longer matters; `manuallyExited` is cleared by `notifyStateSync` once `sideOf` returns non-null and phase is ENDED (the early-return branch clears `sneakTicks`, and when the match state is eventually cleared server-side or the player leaves, `manuallyExited` will reset on next sync where `sideOf == null`).

- [ ] **Step 6: If all five verifications pass, mark the plan complete**

If any step fails, stop and file the failure as a new task in this plan rather than patching silently. Do not proceed to polish until every golden path is green.

---

## Out of scope (explicit non-tasks)

- Hand HUD overlay rendering — not in this plan.
- Changing sneak bind, adding a toggle setting, or a debounce for re-seat.
- Any server-side packet or state changes.
- Adding a forfeit/resign action.
