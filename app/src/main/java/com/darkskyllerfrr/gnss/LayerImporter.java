package com.darkskyllerfrr.gnss;

import org.osmdroid.util.GeoPoint;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class LayerImporter {
    private LayerImporter() {
    }

    public static MapLayer fromShapefile(byte[] data, String name) {
        if (data.length < 100) {
            throw new IllegalArgumentException("Fichier SHP trop court");
        }
        ByteBuffer header = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN);
        if (header.getInt(0) != 9994) {
            throw new IllegalArgumentException("En-tête SHP invalide");
        }
        int fileLength = header.getInt(24) * 2;
        if (fileLength > data.length) {
            fileLength = data.length;
        }
        MapLayer layer = new MapLayer(name);
        int offset = 100;
        while (offset + 8 <= fileLength) {
            int contentLength = header.getInt(offset + 4) * 2;
            offset += 8;
            if (contentLength <= 0 || offset + contentLength > data.length) {
                break;
            }
            byte[] record = Arrays.copyOfRange(data, offset, offset + contentLength);
            offset += contentLength;
            parseShape(record, layer);
        }
        if (layer.isEmpty()) {
            throw new IllegalArgumentException("Aucune géométrie SHP lisible");
        }
        return layer;
    }

    private static void parseShape(byte[] record, MapLayer layer) {
        if (record.length < 4) {
            return;
        }
        ByteBuffer content = ByteBuffer.wrap(record).order(ByteOrder.LITTLE_ENDIAN);
        int shapeType = content.getInt();
        switch (shapeType) {
            case 0:
                return;
            case 1:
            case 11:
            case 21:
                if (content.remaining() >= 16) {
                    layer.points.add(readPoint(content));
                }
                return;
            case 8:
            case 18:
            case 28:
                parseMultiPoint(content, layer);
                return;
            case 3:
            case 13:
            case 23:
                parsePath(content, layer, false);
                return;
            case 5:
            case 15:
            case 25:
                parsePath(content, layer, true);
                return;
            default:
                return;
        }
    }

    private static GeoPoint readPoint(ByteBuffer content) {
        double x = content.getDouble();
        double y = content.getDouble();
        return new GeoPoint(y, x);
    }

    private static void parseMultiPoint(ByteBuffer content, MapLayer layer) {
        if (content.remaining() < 36) {
            return;
        }
        content.position(36);
        int pointCount = content.getInt();
        if (pointCount < 0 || content.remaining() < pointCount * 16) {
            return;
        }
        for (int index = 0; index < pointCount; index++) {
            layer.points.add(readPoint(content));
        }
    }

    private static void parsePath(ByteBuffer content, MapLayer layer, boolean polygon) {
        if (content.remaining() < 40) {
            return;
        }
        content.position(36);
        int partCount = content.getInt();
        int pointCount = content.getInt();
        if (partCount <= 0 || pointCount <= 0
                || content.remaining() < partCount * 4 + pointCount * 16) {
            return;
        }
        int[] parts = new int[partCount];
        for (int index = 0; index < partCount; index++) {
            parts[index] = content.getInt();
        }
        GeoPoint[] points = new GeoPoint[pointCount];
        for (int index = 0; index < pointCount; index++) {
            points[index] = readPoint(content);
        }
        for (int part = 0; part < partCount; part++) {
            int start = parts[part];
            int end = part + 1 < partCount ? parts[part + 1] : pointCount;
            if (start < 0 || end > pointCount || end - start < 2) {
                continue;
            }
            List<GeoPoint> path = new ArrayList<>(Arrays.asList(points).subList(start, end));
            if (polygon) {
                if (!path.get(0).equals(path.get(path.size() - 1))) {
                    path.add(path.get(0));
                }
                layer.polygons.add(path);
            } else {
                layer.lines.add(path);
            }
        }
    }

    public static MapLayer fromKml(String kml, String name) {
        if (kml.contains("<!DOCTYPE")) {
            throw new IllegalArgumentException("DOCTYPE KML non autorisé");
        }
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setExpandEntityReferences(false);
            setFeature(factory, "http://apache.org/xml/features/disallow-doctype-decl", true);
            setFeature(factory, "http://xml.org/sax/features/external-general-entities", false);
            setFeature(factory, "http://xml.org/sax/features/external-parameter-entities", false);
            Document document = factory.newDocumentBuilder().parse(
                    new InputSource(new StringReader(kml))
            );
            MapLayer layer = new MapLayer(name);
            NodeList points = document.getElementsByTagNameNS("*", "Point");
            for (int index = 0; index < points.getLength(); index++) {
                List<GeoPoint> coordinates = readCoordinates((Element) points.item(index));
                if (!coordinates.isEmpty()) {
                    layer.points.add(coordinates.get(0));
                }
            }
            NodeList lines = document.getElementsByTagNameNS("*", "LineString");
            for (int index = 0; index < lines.getLength(); index++) {
                List<GeoPoint> coordinates = readCoordinates((Element) lines.item(index));
                if (coordinates.size() >= 2) {
                    layer.lines.add(coordinates);
                }
            }
            NodeList polygons = document.getElementsByTagNameNS("*", "Polygon");
            for (int index = 0; index < polygons.getLength(); index++) {
                Element polygon = (Element) polygons.item(index);
                NodeList boundaries = polygon.getElementsByTagNameNS("*", "outerBoundaryIs");
                if (boundaries.getLength() == 0) {
                    continue;
                }
                List<GeoPoint> coordinates = readCoordinates((Element) boundaries.item(0));
                if (coordinates.size() >= 3) {
                    if (!coordinates.get(0).equals(coordinates.get(coordinates.size() - 1))) {
                        coordinates.add(coordinates.get(0));
                    }
                    layer.polygons.add(coordinates);
                }
            }
            if (layer.isEmpty()) {
                throw new IllegalArgumentException("Aucune géométrie KML lisible");
            }
            return layer;
        } catch (IllegalArgumentException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IllegalArgumentException("KML invalide", exception);
        }
    }

    private static void setFeature(DocumentBuilderFactory factory, String feature, boolean value) {
        try {
            factory.setFeature(feature, value);
        } catch (Exception ignored) {
        }
    }

    private static List<GeoPoint> readCoordinates(Element parent) {
        NodeList nodes = parent.getElementsByTagNameNS("*", "coordinates");
        List<GeoPoint> points = new ArrayList<>();
        if (nodes.getLength() == 0) {
            return points;
        }
        String text = nodes.item(0).getTextContent();
        for (String tuple : text.trim().split("\\s+")) {
            String[] values = tuple.split(",");
            if (values.length < 2) {
                continue;
            }
            try {
                double longitude = Double.parseDouble(values[0].trim());
                double latitude = Double.parseDouble(values[1].trim());
                points.add(new GeoPoint(latitude, longitude));
            } catch (NumberFormatException ignored) {
            }
        }
        return points;
    }

    public static MapLayer fromCsv(String csv, String name) {
        String[] lines = csv.split("\\r?\\n");
        if (lines.length < 2) {
            throw new IllegalArgumentException("CSV trop court");
        }
        String delimiter = lines[0].contains(";") ? ";" : ",";
        String[] headers = lines[0].split(delimiter);
        int latitudeIndex = findColumn(headers, "latitude", "lat");
        int longitudeIndex = findColumn(headers, "longitude", "lon", "lng");
        if (latitudeIndex < 0 || longitudeIndex < 0) {
            throw new IllegalArgumentException("En-tête CSV invalide");
        }
        MapLayer layer = new MapLayer(name);
        for (int index = 1; index < lines.length; index++) {
            String line = lines[index].trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] values = line.split(delimiter);
            if (values.length <= Math.max(latitudeIndex, longitudeIndex)) {
                continue;
            }
            try {
                double latitude = Double.parseDouble(values[latitudeIndex].trim());
                double longitude = Double.parseDouble(values[longitudeIndex].trim());
                layer.points.add(new GeoPoint(latitude, longitude));
            } catch (NumberFormatException ignored) {
            }
        }
        if (layer.isEmpty()) {
            throw new IllegalArgumentException("Aucun point CSV lisible");
        }
        return layer;
    }

    private static int findColumn(String[] headers, String... names) {
        for (int index = 0; index < headers.length; index++) {
            String header = headers[index].trim().replace("\uFEFF", "").toLowerCase(Locale.ROOT);
            for (String name : names) {
                if (header.equals(name)) {
                    return index;
                }
            }
        }
        return -1;
    }
}
