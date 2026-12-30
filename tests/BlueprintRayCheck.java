package br.com.quantumindustries.client.facility;

/** Camera-space projection is independent of the screen scale and the order in which blocks are drawn. */
public final class BlueprintRayCheck {
    private static void require(boolean ok) {
        if (!ok) throw new AssertionError("Incorrect blueprint selection");
    }
    public static void main(String[] args) {
        int views = 0;
        for (double pitch : new double[]{6, 28, 40, 64, 90}) {
            for (double yaw : new double[]{-32, 58, 148, 238, 0, 90, 180, -90}) {
                double p = Math.toRadians(pitch), a = Math.toRadians(yaw);
                double x = 4.5, y = -2, z = 15;
                double u = Math.cos(a) * x + Math.sin(a) * z;
                double v = Math.sin(p) * (Math.cos(a) * z - Math.sin(a) * x) - Math.cos(p) * y;
                BlueprintRay ray = new BlueprintRay(u, v, 80, pitch, yaw);
                ray.test(3, -x, -y, -z, .12);
                ray.test(4, x, y, z, .46);
                require(ray.cell() == 4);
                views++;
            }
        }
        for (int first : new int[]{1, -1}) {
            BlueprintRay top = new BlueprintRay(0, 0, 8, 90, 0);
            top.test(first + 5, 0, first, 0, .46);
            top.test(5 - first, 0, -first, 0, .46);
            require(top.cell() == 6);
        }
        BlueprintRay gap = new BlueprintRay(.5, 0, 8, 90, 0);
        gap.test(15, 0, 0, 0, .46);
        gap.test(16, 1, 0, 0, .46);
        require(gap.cell() == -1);
        System.out.println("PASS blueprint picking, " + views + " views, occlusion and empty space");
    }
}
