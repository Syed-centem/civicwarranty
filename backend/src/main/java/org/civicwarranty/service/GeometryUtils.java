package org.civicwarranty.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.locationtech.jts.geom.*;
import org.locationtech.jts.io.WKTReader;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Centralizes conversions between REST/GeoJSON coordinates (lat, lng) and
 * MySQL 8.0 SRID 4326 JTS geometries (where EPSG:4326 axis 1 = latitude, axis 2 = longitude).
 */
@Component
public class GeometryUtils {

    public static final int SRID_WGS84 = 4326;
    private static final GeometryFactory GEOMETRY_FACTORY =
            new GeometryFactory(new PrecisionModel(), SRID_WGS84);

    private final ObjectMapper objectMapper;

    public GeometryUtils(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public Point createPoint(double lat, double lng) {
        validateLatLng(lat, lng);
        Point pt = GEOMETRY_FACTORY.createPoint(new Coordinate(lat, lng));
        pt.setSRID(SRID_WGS84);
        return pt;
    }

    public String toPointWkt(double lat, double lng) {
        validateLatLng(lat, lng);
        return String.format(java.util.Locale.ROOT, "POINT(%.8f %.8f)", lat, lng);
    }

    public double extractLat(Point point) {
        return point.getX();
    }

    public double extractLng(Point point) {
        return point.getY();
    }

    public Geometry parseGeometry(String geoJsonOrWkt) {
        if (geoJsonOrWkt == null || geoJsonOrWkt.isBlank()) {
            throw new IllegalArgumentException("Geometry input must not be blank");
        }
        String trimmed = geoJsonOrWkt.trim();
        if (trimmed.startsWith("{")) {
            return parseGeoJson(trimmed);
        }
        return parseWktSwappingIfNeeded(trimmed);
    }

    public Geometry parseGeoJson(String geoJson) {
        try {
            JsonNode root = objectMapper.readTree(geoJson);
            if ("Feature".equalsIgnoreCase(root.path("type").asText())) {
                root = root.path("geometry");
            }
            String type = root.path("type").asText();
            JsonNode coords = root.path("coordinates");
            if ("Point".equalsIgnoreCase(type)) {
                double lng = coords.get(0).asDouble();
                double lat = coords.get(1).asDouble();
                return createPoint(lat, lng);
            }
            if ("LineString".equalsIgnoreCase(type)) {
                Coordinate[] ring = readCoordinateArray(coords);
                LineString ls = GEOMETRY_FACTORY.createLineString(ring);
                ls.setSRID(SRID_WGS84);
                return ls;
            }
            if ("Polygon".equalsIgnoreCase(type)) {
                LinearRing shell = GEOMETRY_FACTORY.createLinearRing(ensureClosed(readCoordinateArray(coords.get(0))));
                LinearRing[] holes = new LinearRing[Math.max(0, coords.size() - 1)];
                for (int i = 1; i < coords.size(); i++) {
                    holes[i - 1] = GEOMETRY_FACTORY.createLinearRing(ensureClosed(readCoordinateArray(coords.get(i))));
                }
                Polygon poly = GEOMETRY_FACTORY.createPolygon(shell, holes);
                poly.setSRID(SRID_WGS84);
                return poly;
            }
            throw new IllegalArgumentException("Unsupported GeoJSON geometry type: " + type);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid GeoJSON geometry: " + e.getMessage(), e);
        }
    }

    private Geometry parseWktSwappingIfNeeded(String wkt) {
        try {
            WKTReader reader = new WKTReader(GEOMETRY_FACTORY);
            Geometry raw = reader.read(wkt);
            // Assume WKT is provided in standard GIS (lng lat) order if first coordinate looks like longitude > 90 or user explicitly supplies WKT;
            // normalize to EPSG:4326 (lat, lng) for MySQL 8 SRID 4326 storage if needed.
            // Specifically: if any coordinate has |x| > 90, treat input as (lng, lat) and swap.
            boolean needsSwap = false;
            for (Coordinate c : raw.getCoordinates()) {
                if (Math.abs(c.x) > 90.0) {
                    needsSwap = true;
                    break;
                }
            }
            if (needsSwap) {
                raw.apply((CoordinateFilter) coord -> {
                    double tmp = coord.x;
                    coord.x = coord.y;
                    coord.y = tmp;
                });
                raw.geometryChanged();
            }
            raw.setSRID(SRID_WGS84);
            return raw;
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid WKT geometry: " + e.getMessage(), e);
        }
    }

    public String toWkt(Geometry geometry) {
        return geometry.toText();
    }

    public ObjectNode toGeoJson(Geometry geometry) {
        ObjectNode node = objectMapper.createObjectNode();
        if (geometry instanceof Point pt) {
            node.put("type", "Point");
            ArrayNode arr = node.putArray("coordinates");
            arr.add(pt.getY());
            arr.add(pt.getX());
            return node;
        }
        if (geometry instanceof LineString ls) {
            node.put("type", "LineString");
            node.set("coordinates", writeCoordinateArray(ls.getCoordinates()));
            return node;
        }
        if (geometry instanceof Polygon poly) {
            node.put("type", "Polygon");
            ArrayNode rings = node.putArray("coordinates");
            rings.add(writeCoordinateArray(poly.getExteriorRing().getCoordinates()));
            for (int i = 0; i < poly.getNumInteriorRing(); i++) {
                rings.add(writeCoordinateArray(poly.getInteriorRingN(i).getCoordinates()));
            }
            return node;
        }
        Polygon env = (Polygon) geometry.getEnvelope();
        return toGeoJson(env);
    }

    public Point computeCentroid(Geometry geometry) {
        Point c = geometry.getCentroid();
        c.setSRID(SRID_WGS84);
        return c;
    }

    public static double haversineMeters(double lat1, double lng1, double lat2, double lng2) {
        double earthRadius = 6_371_000.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return earthRadius * c;
    }

    private Coordinate[] readCoordinateArray(JsonNode arrayNode) {
        List<Coordinate> list = new ArrayList<>();
        for (JsonNode pt : arrayNode) {
            double lng = pt.get(0).asDouble();
            double lat = pt.get(1).asDouble();
            validateLatLng(lat, lng);
            list.add(new Coordinate(lat, lng));
        }
        return list.toArray(new Coordinate[0]);
    }

    private Coordinate[] ensureClosed(Coordinate[] coords) {
        if (coords.length < 3) {
            throw new IllegalArgumentException("Polygon ring requires at least 3 coordinates");
        }
        Coordinate first = coords[0];
        Coordinate last = coords[coords.length - 1];
        if (first.equals2D(last)) {
            return coords;
        }
        Coordinate[] closed = new Coordinate[coords.length + 1];
        System.arraycopy(coords, 0, closed, 0, coords.length);
        closed[coords.length] = new Coordinate(first.x, first.y);
        return closed;
    }

    private ArrayNode writeCoordinateArray(Coordinate[] coords) {
        ArrayNode arr = objectMapper.createArrayNode();
        for (Coordinate c : coords) {
            ArrayNode pt = arr.addArray();
            pt.add(c.y); // GeoJSON [lng, lat]
            pt.add(c.x);
        }
        return arr;
    }

    public static void validateLatLng(double lat, double lng) {
        if (Double.isNaN(lat) || Double.isNaN(lng) || lat < -90.0 || lat > 90.0 || lng < -180.0 || lng > 180.0) {
            throw new IllegalArgumentException("Coordinates out of WGS84 bounds: lat=" + lat + ", lng=" + lng);
        }
    }
}
