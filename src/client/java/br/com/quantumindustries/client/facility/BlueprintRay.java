package br.com.quantumindustries.client.facility;

import org.joml.Intersectiond;
import org.joml.Vector2d;
import org.joml.Vector3d;

/** Inverse of the orthographic blueprint camera. Only run on a click, against the last rendered cubes. */
final class BlueprintRay {
    private final Vector3d start, direction;
    private final Vector2d hit = new Vector2d();
    private double distance = Double.POSITIVE_INFINITY;
    private int cell = -1;

    BlueprintRay(double x, double y, double depth, double pitch, double yaw) {
        double tilt = -Math.toRadians(pitch), turn = -Math.toRadians(yaw);
        start = new Vector3d(x, -y, depth).rotateX(tilt).rotateY(turn);
        direction = new Vector3d(0, 0, -1).rotateX(tilt).rotateY(turn);
    }

    void test(int index, double x, double y, double z, double r) {
        if (Intersectiond.intersectRayAab(start.x, start.y, start.z, direction.x, direction.y, direction.z,
                x - r, y - r, z - r, x + r, y + r, z + r, hit) && hit.x < distance) {
            distance = hit.x;
            cell = index;
        }
    }

    int cell() { return cell; }
}
