package com.darkskyllerfrr.gnss;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Looper;
import android.widget.TextView;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

public class MainActivity extends Activity implements LocationListener {
    private static final int LOCATION_PERMISSION_REQUEST = 1001;
    private static final String[] SUPPORTED_PROVIDERS = {
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER
    };

    private final Set<String> requestedProviders = new HashSet<>();
    private LocationManager locationManager;
    private SpeedometerView speedometerView;
    private TextView statusText;
    private TextView detailsText;
    private Location previousLocation;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        speedometerView = findViewById(R.id.speedometer);
        statusText = findViewById(R.id.statusText);
        detailsText = findViewById(R.id.detailsText);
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

    @Override
    protected void onResume() {
        super.onResume();
        if (hasLocationPermission()) {
            startLocationUpdates();
        }
    }

    @Override
    protected void onPause() {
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
        } else {
            statusText.setText(R.string.status_permission_denied);
            speedometerView.clearSpeed();
        }
    }

    @Override
    public void onLocationChanged(Location location) {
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
}
