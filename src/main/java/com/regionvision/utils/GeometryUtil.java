package com.regionvision.utils;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.util.Vector;

public class GeometryUtil {
    public static List<Location> getCuboidWireframe(World world, Vector min, Vector max, double step) {
        ArrayList<Location> particles = new ArrayList<Location>();
        double minX = min.getX();
        double minY = min.getY();
        double minZ = min.getZ();
        double maxX = max.getX() + 1.0;
        double maxY = max.getY() + 1.0;
        double maxZ = max.getZ() + 1.0;
        particles.addAll(getLine(world, minX, minY, minZ, maxX, minY, minZ, step));
        particles.addAll(getLine(world, minX, minY, minZ, minX, minY, maxZ, step));
        particles.addAll(getLine(world, maxX, minY, minZ, maxX, minY, maxZ, step));
        particles.addAll(getLine(world, minX, minY, maxZ, maxX, minY, maxZ, step));
        particles.addAll(getLine(world, minX, maxY, minZ, maxX, maxY, minZ, step));
        particles.addAll(getLine(world, minX, maxY, minZ, minX, maxY, maxZ, step));
        particles.addAll(getLine(world, maxX, maxY, minZ, maxX, maxY, maxZ, step));
        particles.addAll(getLine(world, minX, maxY, maxZ, maxX, maxY, maxZ, step));
        particles.addAll(getLine(world, minX, minY, minZ, minX, maxY, minZ, step));
        particles.addAll(getLine(world, maxX, minY, minZ, maxX, maxY, minZ, step));
        particles.addAll(getLine(world, minX, minY, maxZ, minX, maxY, maxZ, step));
        particles.addAll(getLine(world, maxX, minY, maxZ, maxX, maxY, maxZ, step));
        return particles;
    }

    private static List<Location> getLine(World world, double x1, double y1, double z1, double x2, double y2, double z2, double step) {
        ArrayList<Location> points = new ArrayList<Location>();
        Vector start = new Vector(x1, y1, z1);
        Vector end = new Vector(x2, y2, z2);
        Vector vector = end.clone().subtract(start);
        double length = vector.length();
        if (length == 0.0) {
            return points;
        }
        Vector stepVector = vector.clone().normalize().multiply(step);
        for (double covered = 0.0; covered < length; covered += step) {
            points.add(start.clone().toLocation(world));
            start.add(stepVector);
        }
        return points;
    }

    public record CuboidBounds(Vector min, Vector max) {
    }

    // Immutable geometry snapshot of a region: outlineXZ is null for cuboids and flattened [x,z,...] for polygons.
    public record RegionShape(boolean own, double minX, double minY, double minZ, double maxX, double maxY, double maxZ, double[] outlineXZ) {
    }

    // Adds wireframe points of the region clipped to the box around the player.
    // The horizontal border is drawn at the player's Y level (clamped to the region's vertical range).
    public static void addNearbyPoints(List<Location> out, World world, RegionShape shape, double px, double py, double pz, double radius, double verticalRange, double step) {
        double safeStep = step <= 0.0 ? 0.75 : Math.max(step, 0.05);
        double minX = px - radius;
        double maxX = px + radius;
        double minY = py - verticalRange;
        double maxY = py + verticalRange;
        double minZ = pz - radius;
        double maxZ = pz + radius;
        double bottom = shape.minY();
        double top = shape.maxY() + 1.0;
        double yLevel = Math.min(Math.max(py, bottom), top);
        if (shape.outlineXZ() == null) {
            double x1 = shape.minX();
            double x2 = shape.maxX() + 1.0;
            double z1 = shape.minZ();
            double z2 = shape.maxZ() + 1.0;
            addClippedLine(out, world, x1, yLevel, z1, x2, yLevel, z1, safeStep, minX, maxX, minY, maxY, minZ, maxZ);
            addClippedLine(out, world, x2, yLevel, z1, x2, yLevel, z2, safeStep, minX, maxX, minY, maxY, minZ, maxZ);
            addClippedLine(out, world, x2, yLevel, z2, x1, yLevel, z2, safeStep, minX, maxX, minY, maxY, minZ, maxZ);
            addClippedLine(out, world, x1, yLevel, z2, x1, yLevel, z1, safeStep, minX, maxX, minY, maxY, minZ, maxZ);
            addClippedLine(out, world, x1, bottom, z1, x1, top, z1, safeStep, minX, maxX, minY, maxY, minZ, maxZ);
            addClippedLine(out, world, x2, bottom, z1, x2, top, z1, safeStep, minX, maxX, minY, maxY, minZ, maxZ);
            addClippedLine(out, world, x2, bottom, z2, x2, top, z2, safeStep, minX, maxX, minY, maxY, minZ, maxZ);
            addClippedLine(out, world, x1, bottom, z2, x1, top, z2, safeStep, minX, maxX, minY, maxY, minZ, maxZ);
        } else {
            double[] pts = shape.outlineXZ();
            int n = pts.length / 2;
            for (int i = 0; i < n; i++) {
                double ax = pts[i * 2];
                double az = pts[i * 2 + 1];
                int j = (i + 1) % n;
                double bx = pts[j * 2];
                double bz = pts[j * 2 + 1];
                addClippedLine(out, world, ax, yLevel, az, bx, yLevel, bz, safeStep, minX, maxX, minY, maxY, minZ, maxZ);
                addClippedLine(out, world, ax, bottom, az, ax, top, az, safeStep, minX, maxX, minY, maxY, minZ, maxZ);
            }
        }
    }

    private static void addClippedLine(List<Location> out, World world, double x1, double y1, double z1, double x2, double y2, double z2, double step, double minX, double maxX, double minY, double maxY, double minZ, double maxZ) {
        double[] seg = clipSegment(x1, y1, z1, x2, y2, z2, minX, maxX, minY, maxY, minZ, maxZ);
        if (seg == null) {
            return;
        }
        double dx = seg[3] - seg[0];
        double dy = seg[4] - seg[1];
        double dz = seg[5] - seg[2];
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1e-9) {
            return;
        }
        double ux = dx / length;
        double uy = dy / length;
        double uz = dz / length;
        for (double covered = 0.0; covered < length; covered += step) {
            out.add(new Location(world, seg[0] + ux * covered, seg[1] + uy * covered, seg[2] + uz * covered));
        }
    }

    // Liang-Barsky segment clipping. Returns {x1,y1,z1,x2,y2,z2} or null when the segment does not touch the box.
    public static double[] clipSegment(double x1, double y1, double z1, double x2, double y2, double z2, double minX, double maxX, double minY, double maxY, double minZ, double maxZ) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double dz = z2 - z1;
        double[] t = {0.0, 1.0};
        if (!clipAxis(x1, dx, minX, maxX, t) || !clipAxis(y1, dy, minY, maxY, t) || !clipAxis(z1, dz, minZ, maxZ, t)) {
            return null;
        }
        double t0 = Math.max(0.0, t[0]);
        double t1 = Math.min(1.0, t[1]);
        if (t0 > t1) {
            return null;
        }
        return new double[]{x1 + dx * t0, y1 + dy * t0, z1 + dz * t0, x1 + dx * t1, y1 + dy * t1, z1 + dz * t1};
    }

    private static boolean clipAxis(double p, double d, double min, double max, double[] t) {
        if (Math.abs(d) < 1e-12) {
            return p >= min && p <= max;
        }
        double a = (min - p) / d;
        double b = (max - p) / d;
        if (a > b) {
            double tmp = a;
            a = b;
            b = tmp;
        }
        if (a > t[0]) {
            t[0] = a;
        }
        if (b < t[1]) {
            t[1] = b;
        }
        return t[0] <= t[1];
    }
}
