package com.darkskyllerfrr.gnss;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.osmdroid.util.GeoPoint;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class LayerStore {
    private static final String FILE_NAME = "layers.json";

    private LayerStore() {
    }

    public static List<MapLayer> load(Context context) {
        File file = new File(context.getFilesDir(), FILE_NAME);
        if (!file.exists()) {
            return new ArrayList<>();
        }
        try (Reader reader = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            StringBuilder content = new StringBuilder();
            char[] buffer = new char[4096];
            int read;
            while ((read = reader.read(buffer)) != -1) {
                content.append(buffer, 0, read);
            }
            JSONArray array = new JSONArray(content.toString());
            List<MapLayer> layers = new ArrayList<>();
            for (int index = 0; index < array.length(); index++) {
                layers.add(fromJson(array.getJSONObject(index)));
            }
            return layers;
        } catch (Exception exception) {
            return new ArrayList<>();
        }
    }

    public static void save(Context context, List<MapLayer> layers) throws IOException {
        File file = new File(context.getFilesDir(), FILE_NAME);
        try (Writer writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            try {
                writer.write(layersToJson(layers).toString());
            } catch (JSONException exception) {
                throw new IOException(exception);
            }
        }
    }

    private static JSONArray layersToJson(List<MapLayer> layers) throws JSONException {
        JSONArray array = new JSONArray();
        for (MapLayer layer : layers) {
            JSONObject object = new JSONObject();
            object.put("name", layer.name);
            object.put("visible", layer.visible);
            object.put("points", pointsToJson(layer.points));
            object.put("lines", pathsToJson(layer.lines));
            object.put("polygons", pathsToJson(layer.polygons));
            array.put(object);
        }
        return array;
    }

    private static JSONArray pointsToJson(List<GeoPoint> points) throws JSONException {
        JSONArray array = new JSONArray();
        for (GeoPoint point : points) {
            JSONArray item = new JSONArray();
            item.put(point.getLatitude());
            item.put(point.getLongitude());
            array.put(item);
        }
        return array;
    }

    private static JSONArray pathsToJson(List<List<GeoPoint>> paths) throws JSONException {
        JSONArray array = new JSONArray();
        for (List<GeoPoint> path : paths) {
            array.put(pointsToJson(path));
        }
        return array;
    }

    private static MapLayer fromJson(JSONObject object) throws JSONException {
        MapLayer layer = new MapLayer(object.getString("name"));
        layer.visible = object.optBoolean("visible", true);
        layer.points.addAll(pointsFromJson(object.optJSONArray("points")));
        layer.lines.addAll(pathsFromJson(object.optJSONArray("lines")));
        layer.polygons.addAll(pathsFromJson(object.optJSONArray("polygons")));
        return layer;
    }

    private static List<GeoPoint> pointsFromJson(JSONArray array) throws JSONException {
        List<GeoPoint> points = new ArrayList<>();
        if (array == null) {
            return points;
        }
        for (int index = 0; index < array.length(); index++) {
            JSONArray item = array.getJSONArray(index);
            points.add(new GeoPoint(item.getDouble(0), item.getDouble(1)));
        }
        return points;
    }

    private static List<List<GeoPoint>> pathsFromJson(JSONArray array) throws JSONException {
        List<List<GeoPoint>> paths = new ArrayList<>();
        if (array == null) {
            return paths;
        }
        for (int index = 0; index < array.length(); index++) {
            paths.add(pointsFromJson(array.getJSONArray(index)));
        }
        return paths;
    }
}
