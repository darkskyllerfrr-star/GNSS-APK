package com.darkskyllerfrr.gnss;

import org.osmdroid.util.GeoPoint;

import java.util.ArrayList;
import java.util.List;

public class MapLayer {
    public String name;
    public boolean visible = true;
    public final List<GeoPoint> points = new ArrayList<>();
    public final List<List<GeoPoint>> lines = new ArrayList<>();
    public final List<List<GeoPoint>> polygons = new ArrayList<>();

    public MapLayer(String name) {
        this.name = name;
    }

    public boolean isEmpty() {
        return points.isEmpty() && lines.isEmpty() && polygons.isEmpty();
    }
}
