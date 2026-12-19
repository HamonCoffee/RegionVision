package com.regionvision.utils;

public class GeometryUtilCheck {
    public static void main(String[] args) {
        double[] seg = GeometryUtil.clipSegment(-10, 5, 0, 10, 5, 0, -2, 2, 0, 10, -2, 2);
        check(seg != null, "crossing segment must be clipped");
        check(near(seg[0], -2) && near(seg[1], 5) && near(seg[2], 0), "clipped start");
        check(near(seg[3], 2) && near(seg[4], 5) && near(seg[5], 0), "clipped end");

        check(GeometryUtil.clipSegment(5, 5, 5, 10, 5, 5, -2, 2, 0, 10, -2, 2) == null, "outside segment must be rejected");

        seg = GeometryUtil.clipSegment(0, -10, 0, 0, 10, 0, -5, 5, 0, 3, -5, 5);
        check(seg != null && near(seg[1], 0) && near(seg[4], 3), "vertical segment must be clipped by Y");

        seg = GeometryUtil.clipSegment(0, 1, 0, 1, 1, 1, -5, 5, -5, 5, -5, 5);
        check(seg != null && near(seg[0], 0) && near(seg[3], 1), "inside segment must be unchanged");

        seg = GeometryUtil.clipSegment(0, 1, 0, 0, 1, 0, 1, 2, 0, 2, 0, 2);
        check(seg == null, "zero-length segment outside must be rejected");

        System.out.println("GeometryUtilCheck OK");
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-9;
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
