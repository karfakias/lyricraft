package dev.lyricraft.hud.style;

import dev.lyricraft.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * The cinematic camera while you're on the move: running, riding, flying, gliding. Like the
 * Minecraft edits of someone flying over their base, without anyone holding a camera: a chase
 * cam behind you, tracking from the side, a shot from in front with you coming at it, a high
 * drone, a low tracking shot, and when there's something built nearby (see {@link WorldScan})
 * a slow orbit around it with you flying through. It cuts to a new shot on every line.
 *
 * <p>Only on the Full cinematic setting. It only moves the view: you still steer and aim
 * exactly like normal. It goes straight back to your own view when you stop, open a menu or
 * attack / use something, so it never gets in the way of actually playing.
 */
public final class MovingShots {
	private MovingShots() {}

	private enum Kind { CHASE, SIDE, FRONT, DRONE, LOW, ORBIT }

	/** Order the shots come in (the orbit only when there's a build to orbit). */
	private static final Kind[] ORDER = {Kind.CHASE, Kind.SIDE, Kind.DRONE, Kind.FRONT, Kind.LOW, Kind.CHASE, Kind.ORBIT, Kind.SIDE};

	/** Faster than this (blocks a second) for a moment and the moving shots start. */
	private static final float GO = 3.2f, STOP = 1.6f;

	private static Kind kind;
	private static int next, sideSign = 1;
	private static boolean moving;
	private static float movingFor, slowFor, orbitAngle;
	private static long since, lastSeen;
	private static Vec3 lastPos, velocity = Vec3.ZERO, heading = new Vec3(0, 0, 1);
	/** The camera, kept relative to you (so it never lags behind at speed), and where it looks. */
	private static Vec3 camRel;
	private static boolean announced;
	private static long lastCam;

	/** Called every frame by the Edit style. */
	static void tick(Minecraft mc, float dt, Config.Cinematic mode, boolean visible) {
		lastSeen = System.nanoTime();
		var p = mc.player;
		dt = Math.min(dt, 0.1f);
		if (p == null) {
			stop();
			return;
		}
		// how fast you're really going (on a boat or a horse too), smoothed
		Vec3 pos = p.getRootVehicle().position();
		if (lastPos != null && dt > 0.0001f) {
			Vec3 v = pos.subtract(lastPos).scale(1f / dt);
			if (v.length() > 150) v = Vec3.ZERO; // a teleport
			velocity = velocity.lerp(v, 1f - (float) Math.exp(-dt * 4f));
		}
		lastPos = pos;
		boolean air = p.isFallFlying() || p.getAbilities().flying;
		Vec3 flat = new Vec3(velocity.x, air ? velocity.y : 0, velocity.z);
		double speed = flat.length();
		if (speed > 1.0) heading = heading.lerp(flat.normalize(), 1f - (float) Math.exp(-dt * 2.5f)).normalize();

		var o = mc.options;
		boolean busy = o.keyAttack.isDown() || o.keyUse.isDown() || mc.gui.screen() != null || p.isSleeping() || p.isDeadOrDying()
				|| p.isScoping() || !mc.options.getCameraType().isFirstPerson();
		if (!visible || mode != Config.Cinematic.FULL || busy) {
			stop();
			return;
		}
		if (speed > GO) {
			movingFor += dt;
			slowFor = 0;
		} else if (speed < STOP) {
			slowFor += dt;
			movingFor = 0;
		}
		if (!moving && movingFor > 0.5f) {
			moving = true;
			cut(false);
			if (!announced) {
				announced = true;
				var mod = dev.lyricraft.LyricraftClient.get();
				dev.lyricraft.hud.Tips.movingShot(mc, mod.config, mod.menuKey());
			}
		}
		if (moving && slowFor > 0.8f) stop();
		if (moving && kind == Kind.ORBIT) orbitAngle += dt * 9f;
		// no new line for a while: cut anyway, so a long instrumental still looks alive
		if (moving && (System.nanoTime() - since) / 1e9f > 9f) cut(false);
	}

	private static void stop() {
		moving = false;
		kind = null;
		camRel = null;
		movingFor = 0;
	}

	/** True while you're moving fast enough to be filmed on the move. */
	public static boolean moving() {
		return moving && System.nanoTime() - lastSeen < 250_000_000L;
	}

	static boolean active() {
		return moving() && kind != null;
	}

	/** The way you're going (smoothed), and how fast. */
	static Vec3 heading() {
		return heading;
	}

	static double speed() {
		return velocity.length();
	}

	/** A new line (or the drop): the next shot. Near a build, the orbit comes up more often. */
	static void cut(boolean big) {
		if (!moving) return;
		WorldScan.Build b = WorldScan.build();
		boolean nearBuild = b != null && lastPos != null && lastPos.distanceTo(b.center()) < b.radius() + 50;
		Kind k;
		if (big) k = nearBuild ? Kind.ORBIT : Kind.DRONE;
		else if (nearBuild && kind != Kind.ORBIT && (next % 2 == 0)) k = Kind.ORBIT;
		else {
			do {
				k = ORDER[next++ % ORDER.length];
			} while (k == kind || k == Kind.ORBIT && !nearBuild);
		}
		if (k == Kind.SIDE) sideSign = -sideSign;
		if (k == Kind.ORBIT && kind != Kind.ORBIT && b != null && lastPos != null) {
			// start the orbit on your side of the build
			Vec3 d = lastPos.subtract(b.center());
			orbitAngle = (float) Math.toDegrees(Math.atan2(d.z, d.x)) - 35f;
		}
		boolean first = kind == null;
		kind = k;
		since = System.nanoTime();
		if (!first) camRel = null; // a straight cut to the new shot
		EditCamera.hit(0.15f, 0f);
	}

	/** The camera for this frame: {x, y, z, yaw, pitch}, or null. */
	static double[] camera(Entity entity, Vec3 eye) {
		Minecraft mc = Minecraft.getInstance();
		if (!active() || entity != mc.player || mc.level == null) return null;
		Vec3 h = heading;
		Vec3 flatH = new Vec3(h.x, 0, h.z);
		flatH = flatH.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : flatH.normalize();
		Vec3 side = flatH.cross(new Vec3(0, 1, 0)).normalize();
		Vec3 subject = eye.add(0, -0.3, 0);
		Vec3 want, lookAt = subject;
		float t = (System.nanoTime() - since) / 1e9f;
		switch (kind) {
			case CHASE -> want = flatH.scale(-6.5).add(0, 2.2, 0);
			case SIDE -> want = side.scale(5.5 * sideSign).add(flatH.scale(1.5)).add(0, 0.8, 0);
			case FRONT -> {
				// in front, a little off to the side, you coming at the camera
				want = flatH.scale(7).add(side.scale(1.6)).add(0, 1.0, 0);
			}
			case DRONE -> {
				want = flatH.scale(-11).add(0, 9, 0);
				lookAt = subject.add(flatH.scale(8)); // looking a bit ahead of you, at where you're going
			}
			case LOW -> want = side.scale(3.2 * sideSign).add(flatH.scale(3)).add(0, -0.9, 0);
			case ORBIT -> {
				WorldScan.Build b = WorldScan.build();
				if (b == null) {
					want = flatH.scale(-6.5).add(0, 2.2, 0);
					break;
				}
				double r = b.radius() + 14, a = Math.toRadians(orbitAngle);
				Vec3 cam = new Vec3(b.center().x + Math.cos(a) * r, Math.max(b.top() + 7, eye.y + 2), b.center().z + Math.sin(a) * r);
				want = cam.subtract(eye);
				// keep both in the shot: mostly the build, pulled towards you
				lookAt = b.center().lerp(subject, 0.35);
			}
			default -> want = flatH.scale(-6.5).add(0, 2.2, 0);
		}
		// glide into the shot (a quick whip on the very first one), then stay with you
		long nowN = System.nanoTime();
		float fdt = lastCam == 0 ? 0.016f : Math.min(0.1f, (nowN - lastCam) / 1e9f);
		lastCam = nowN;
		// a sharp turn would swing the camera straight through you: cut instead
		if (camRel != null && camRel.lengthSqr() > 1e-4 && camRel.normalize().dot(want.normalize()) < 0.35) camRel = want;
		if (camRel == null) camRel = kind == Kind.ORBIT ? want : want.scale(0.85);
		float follow = kind == Kind.ORBIT ? 2.5f : 5f;
		camRel = camRel.lerp(want, 1f - (float) Math.exp(-fdt * follow));
		// don't put the camera inside a wall: pull in towards you
		double len = camRel.length();
		Vec3 dir = len < 1e-4 ? new Vec3(0, 1, 0) : camRel.scale(1 / len);
		double room = CinematicShots.room(mc.level, entity, eye, dir, len);
		Vec3 pos = eye.add(dir.scale(Math.min(len, room)));
		if (Math.min(len, room) < 2.0) return null; // boxed in: your own view for a moment rather than the inside of your head
		if (kind == Kind.ORBIT && room < len - 0.5) {
			// something between you and the orbit spot: film from where it's clear instead
			pos = eye.add(dir.scale(room));
		}
		// a tiny bit of drift, like it's handheld
		pos = pos.add(0, 0.08 * Math.sin(t * 1.7), 0);
		Vec3 look = lookAt.subtract(pos);
		double hd = Math.sqrt(look.x * look.x + look.z * look.z);
		float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
		float pitch = (float) -Math.toDegrees(Math.atan2(look.y, hd));
		return new double[]{pos.x, pos.y, pos.z, yaw, pitch};
	}
}
