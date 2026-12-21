package com.darkskyllerfrr.gnss;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.location.GnssStatus;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.widget.ListView;
import android.widget.TabHost;
import android.widget.TextView;
import android.widget.Toast;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Overlay;
import org.osmdroid.views.overlay.Polyline;
import org.osmdroid.views.overlay.Polygon;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

public class MainActivity extends Activity implements LocationListener {
    private static final int LOCATION_PERMISSION_REQUEST = 1001;
    private static final int IMPORT_LAYER_REQUEST = 1002;
    private static final String MANUAL_LAYER_NAME = "Points GPS";
    private static final int CONSTELLATION_NAVIC = 7;
    private static final String[] SUPPORTED_PROVIDERS = {
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER
    };

    private final Set<String> requestedProviders = new HashSet<>();
    private final List<Overlay> layerOverlays = new ArrayList<>();
    private LocationManager locationManager;
    private SpeedometerView speedometerView;
    private TextView statusText;
    private TextView detailsText;
    private Location previousLocation;
    private Location lastLocation;
    private MapView mapView;
    private Marker locationMarker;
    private boolean mapCentered;
    private ConstellationSkyPlotView constellationSkyPlotView;
    private TextView satelliteSummaryText;
    private TextView constellationCountsText;
    private boolean gnssStatusRegistered;
    private List<MapLayer> layers = new ArrayList<>();
    private MapLayer manualLayer;
    private LayerAdapter layerAdapter;
    private TextView pointCounterText;

    private final GnssStatus.Callback gnssStatusCallback = new GnssStatus.Callback() {
        @Override
        public void onStarted() {
        }

        @Override
        public void onStopped() {
            clearConstellationStatus();
        }

        @Override
        public void onFirstFix(int ttffMillis) {
        }

        @Override
        public void onSatelliteStatusChanged(GnssStatus status) {
            updateConstellationStatus(status);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Configuration.getInstance().setUserAgentValue(getPackageName());
        File baseDir = getExternalFilesDir(null);
        if (baseDir != null) {
            Configuration.getInstance().setOsmdroidBasePath(baseDir);
            Configuration.getInstance().setOsmdroidTileCache(new File(baseDir, "tiles"));
        }
        setContentView(R.layout.activity_main);
        TabHost tabHost = findViewById(R.id.tabHost);
        tabHost.setup();
        tabHost.addTab(tabHost.newTabSpec("speed")
                .setIndicator(createTabIndicator(getString(R.string.tab_speed)))
                .setContent(R.id.tab_speed));
        tabHost.addTab(tabHost.newTabSpec("map")
                .setIndicator(createTabIndicator(getString(R.string.tab_map)))
                .setContent(R.id.tab_map));
        tabHost.addTab(tabHost.newTabSpec("constellations")
                .setIndicator(createTabIndicator(getString(R.string.tab_constellations)))
                .setContent(R.id.tab_constellations));
        tabHost.addTab(tabHost.newTabSpec("layers")
                .setIndicator(createTabIndicator(getString(R.string.tab_layers)))
                .setContent(R.id.tab_layers));
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        speedometerView = findViewById(R.id.speedometer);
        statusText = findViewById(R.id.statusText);
        detailsText = findViewById(R.id.detailsText);
        mapView = findViewById(R.id.mapView);
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(16.0);
        constellationSkyPlotView = findViewById(R.id.constellationSkyPlot);
        satelliteSummaryText = findViewById(R.id.satelliteSummaryText);
        constellationCountsText = findViewById(R.id.constellationCountsText);
        pointCounterText = findViewById(R.id.pointCounterText);
        layers = LayerStore.load(this);
        manualLayer = null;
        for (MapLayer layer : layers) {
            if (MANUAL_LAYER_NAME.equals(layer.name)) {
                manualLayer = layer;
                break;
            }
        }
        if (manualLayer == null) {
            manualLayer = new MapLayer(MANUAL_LAYER_NAME);
            layers.add(manualLayer);
        }
        layerAdapter = new LayerAdapter(this, layers, this::onLayersChanged);
        ListView layerListView = findViewById(R.id.layerListView);
        layerListView.setAdapter(layerAdapter);
        layerListView.setEmptyView(findViewById(R.id.layersEmptyText));
        findViewById(R.id.importLayerButton).setOnClickListener(v -> openLayerPicker());
        findViewById(R.id.addGpsPointButton).setOnClickListener(v -> addGpsPoint());
        updatePointCounter();
        rebuildLayerOverlays();
        if (!hasLocationPermission()) {
            requestPermissions(
                    new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    },
                    LOCATION_PERMISSION_REQUEST
            );
        }
    }

    private TextView createTabIndicator(String label) {
        TextView indicator = (TextView) getLayoutInflater().inflate(R.layout.tab_indicator, null);
        indicator.setText(label);
        return indicator;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (hasLocationPermission()) {
            startLocationUpdates();
            startGnssStatusUpdates();
        }
    }

    @Override
    protected void onPause() {
        stopGnssStatusUpdates();
        stopLocationUpdates();
        super.onPause();
    }

    private boolean hasLocationPermission() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressLint("MissingPermission")
    private void startLocationUpdates() {
        if (!hasLocationPermission()) {
            return;
        }
        boolean requested = false;
        boolean permissionDenied = false;
        boolean providerError = false;
        for (String provider : SUPPORTED_PROVIDERS) {
            if (requestedProviders.contains(provider)) {
                continue;
            }
            try {
                if (!locationManager.isProviderEnabled(provider)) {
                    continue;
                }
                locationManager.requestLocationUpdates(
                        provider,
                        1000L,
                        0.5f,
                        this,
                        Looper.getMainLooper()
                );
                requestedProviders.add(provider);
                requested = true;
            } catch (SecurityException exception) {
                permissionDenied = true;
            } catch (IllegalArgumentException exception) {
                providerError = true;
            }
        }
        if (permissionDenied) {
            statusText.setText(R.string.status_permission_denied);
            speedometerView.clearSpeed();
            return;
        }
        if (requestedProviders.isEmpty()) {
            speedometerView.clearSpeed();
            statusText.setText(
                    providerError || hasEnabledProvider()
                            ? R.string.status_unavailable
                            : R.string.status_location_disabled
            );
            return;
        }
        if (requested) {
            speedometerView.clearSpeed();
            detailsText.setText(R.string.location_details_placeholder);
            statusText.setText(R.string.status_waiting);
        }
    }

    @SuppressLint("MissingPermission")
    private void stopLocationUpdates() {
        if (!requestedProviders.isEmpty()) {
            locationManager.removeUpdates(this);
            requestedProviders.clear();
        }
        previousLocation = null;
    }

    private void startGnssStatusUpdates() {
        if (gnssStatusRegistered || !hasLocationPermission()) {
            return;
        }
        try {
            locationManager.registerGnssStatusCallback(
                    gnssStatusCallback,
                    new Handler(Looper.getMainLooper())
            );
            gnssStatusRegistered = true;
        } catch (SecurityException | IllegalArgumentException exception) {
            constellationSkyPlotView.clearStatus();
        }
    }

    private void stopGnssStatusUpdates() {
        if (gnssStatusRegistered) {
            locationManager.unregisterGnssStatusCallback(gnssStatusCallback);
            gnssStatusRegistered = false;
        }
        clearConstellationStatus();
    }

    private void updateConstellationStatus(GnssStatus status) {
        constellationSkyPlotView.updateStatus(status);
        int[] counts = new int[8];
        int usedInFix = 0;
        for (int index = 0; index < status.getSatelliteCount(); index++) {
            int constellation = status.getConstellationType(index);
            if (constellation >= 0 && constellation < counts.length) {
                counts[constellation]++;
            }
            if (status.usedInFix(index)) {
                usedInFix++;
            }
        }
        satelliteSummaryText.setText(getString(
                R.string.satellite_summary,
                status.getSatelliteCount(),
                usedInFix
        ));
        constellationCountsText.setText(getString(
                R.string.constellation_counts,
                counts[GnssStatus.CONSTELLATION_GPS],
                counts[GnssStatus.CONSTELLATION_GLONASS],
                counts[GnssStatus.CONSTELLATION_GALILEO],
                counts[GnssStatus.CONSTELLATION_BEIDOU],
                counts[GnssStatus.CONSTELLATION_QZSS],
                counts[CONSTELLATION_NAVIC],
                counts[GnssStatus.CONSTELLATION_SBAS]
        ));
    }

    private void clearConstellationStatus() {
        constellationSkyPlotView.clearStatus();
        satelliteSummaryText.setText(R.string.satellite_summary_placeholder);
        constellationCountsText.setText(R.string.constellation_counts_placeholder);
    }

    private boolean hasEnabledProvider() {
        for (String provider : locationManager.getProviders(true)) {
            if (isSupportedProvider(provider)) {
                return true;
            }
        }
        return false;
    }

    private boolean isSupportedProvider(String provider) {
        return LocationManager.GPS_PROVIDER.equals(provider)
                || LocationManager.NETWORK_PROVIDER.equals(provider);
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != LOCATION_PERMISSION_REQUEST) {
            return;
        }
        if (hasLocationPermission()) {
            startLocationUpdates();
            startGnssStatusUpdates();
        } else {
            statusText.setText(R.string.status_permission_denied);
            speedometerView.clearSpeed();
        }
    }

    @Override
    public void onLocationChanged(Location location) {
        lastLocation = location;
        if (previousLocation != null
                && !Objects.equals(previousLocation.getProvider(), location.getProvider())) {
            previousLocation = null;
        }
        float speedKmh = readSpeedKmh(location);
        previousLocation = location;
        speedometerView.setSpeedKmh(speedKmh);
        boolean gps = LocationManager.GPS_PROVIDER.equals(location.getProvider());
        statusText.setText(gps ? R.string.status_active : R.string.status_network_active);
        double altitude = location.hasAltitude() ? location.getAltitude() : 0.0;
        float accuracy = location.hasAccuracy() ? location.getAccuracy() : 0.0f;
        String providerName = getString(gps ? R.string.provider_gps : R.string.provider_network);
        detailsText.setText(getString(
                R.string.location_details,
                location.getLatitude(),
                location.getLongitude(),
                altitude,
                accuracy,
                speedKmh,
                speedKmh / 1.852f,
                providerName
        ));
        updateMap(location);
    }

    private void updateMap(Location location) {
        GeoPoint point = new GeoPoint(location.getLatitude(), location.getLongitude());
        if (locationMarker == null) {
            locationMarker = new Marker(mapView);
        }
        locationMarker.setPosition(point);
        if (!mapView.getOverlays().contains(locationMarker)) {
            mapView.getOverlays().add(locationMarker);
        }
        if (!mapCentered) {
            mapView.getController().setCenter(point);
            mapView.getController().setZoom(16.0);
            mapCentered = true;
        }
        mapView.invalidate();
    }

    private float readSpeedKmh(Location location) {
        if (location.hasSpeed()) {
            return location.getSpeed() * 3.6f;
        }
        if (previousLocation != null) {
            long elapsedMillis = location.getTime() - previousLocation.getTime();
            if (elapsedMillis > 0) {
                float distanceMeters = previousLocation.distanceTo(location);
                return distanceMeters / (elapsedMillis / 1000.0f) * 3.6f;
            }
        }
        return 0.0f;
    }

    @SuppressLint("MissingPermission")
    @Override
    public void onProviderDisabled(String provider) {
        if (!isSupportedProvider(provider)) {
            return;
        }
        locationManager.removeUpdates(this);
        requestedProviders.clear();
        previousLocation = null;
        startLocationUpdates();
    }

    @Override
    public void onProviderEnabled(String provider) {
        if (isSupportedProvider(provider)) {
            startLocationUpdates();
        }
    }

    private void openLayerPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, IMPORT_LAYER_REQUEST);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != IMPORT_LAYER_REQUEST || resultCode != RESULT_OK
                || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        try {
            String displayName = getDisplayName(uri);
            String extension = getExtension(displayName);
            String baseName = displayName;
            int dot = displayName.lastIndexOf('.');
            if (dot > 0) {
                baseName = displayName.substring(0, dot);
            }
            byte[] content = readBytes(uri);
            MapLayer layer;
            switch (extension) {
                case "shp":
                    layer = LayerImporter.fromShapefile(content, baseName);
                    break;
                case "kml":
                    layer = LayerImporter.fromKml(new String(content, StandardCharsets.UTF_8), baseName);
                    break;
                case "txt":
                    layer = LayerImporter.fromCsv(new String(content, StandardCharsets.UTF_8), baseName);
                    break;
                default:
                    throw new IllegalArgumentException("Format nonsupporté");
            }
            layers.add(layer);
            onLayersChanged();
            Toast.makeText(this, getString(R.string.layer_imported, layer.name), Toast.LENGTH_SHORT).show();
        } catch (Exception exception) {
            Toast.makeText(
                    this,
                    getString(R.string.layer_import_error, exception.getMessage()),
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    private String getDisplayName(Uri uri) {
        String name = null;
        try (Cursor cursor = getContentResolver().query(
                uri,
                new String[]{OpenableColumns.DISPLAY_NAME},
                null,
                null,
                null
        )) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) {
                    name = cursor.getString(index);
                }
            }
        } catch (Exception ignored) {
        }
        if (name == null || name.trim().isEmpty()) {
            name = uri.getLastPathSegment();
        }
        if (name == null || name.trim().isEmpty()) {
            name = "couche";
        }
        return name;
    }

    private String getExtension(String name) {
        int dot = name.lastIndexOf('.');
        return dot >= 0 ? name.substring(dot + 1).toLowerCase(Locale.ROOT) : "";
    }

    private byte[] readBytes(Uri uri) throws IOException {
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IOException("Fichier illisible");
            }
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
            }
            return output.toByteArray();
        }
    }

    private void addGpsPoint() {
        if (lastLocation == null) {
            Toast.makeText(this, R.string.gps_position_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        manualLayer.points.add(new GeoPoint(lastLocation.getLatitude(), lastLocation.getLongitude()));
        onLayersChanged();
    }

    private void onLayersChanged() {
        if (!layers.contains(manualLayer)) {
            manualLayer = new MapLayer(MANUAL_LAYER_NAME);
            layers.add(manualLayer);
        }
        try {
            LayerStore.save(this, layers);
        } catch (IOException exception) {
            Toast.makeText(this, R.string.layer_save_error, Toast.LENGTH_SHORT).show();
        }
        rebuildLayerOverlays();
        updatePointCounter();
        layerAdapter.notifyDataSetChanged();
    }

    private void updatePointCounter() {
        pointCounterText.setText(getString(R.string.point_counter, manualLayer.points.size()));
    }

    private void rebuildLayerOverlays() {
        if (mapView == null) {
            return;
        }
        mapView.getOverlays().removeAll(layerOverlays);
        layerOverlays.clear();
        for (MapLayer layer : layers) {
            if (!layer.visible) {
                continue;
            }
            for (GeoPoint point : layer.points) {
                Marker marker = new Marker(mapView);
                marker.setPosition(point);
                layerOverlays.add(marker);
            }
            for (List<GeoPoint> line : layer.lines) {
                Polyline polyline = new Polyline(mapView);
                polyline.setPoints(line);
                polyline.setColor(Color.rgb(79, 195, 247));
                polyline.setWidth(5.0f);
                layerOverlays.add(polyline);
            }
            for (List<GeoPoint> polygonPoints : layer.polygons) {
                Polygon polygon = new Polygon(mapView);
                polygon.setPoints(polygonPoints);
                polygon.setFillColor(Color.argb(60, 79, 195, 247));
                polygon.setStrokeColor(Color.rgb(79, 195, 247));
                polygon.setStrokeWidth(3.0f);
                layerOverlays.add(polygon);
            }
        }
        for (Overlay overlay : layerOverlays) {
            mapView.getOverlays().add(overlay);
        }
        if (locationMarker != null && !mapView.getOverlays().contains(locationMarker)) {
            mapView.getOverlays().add(locationMarker);
        }
        mapView.invalidate();
    }
}
