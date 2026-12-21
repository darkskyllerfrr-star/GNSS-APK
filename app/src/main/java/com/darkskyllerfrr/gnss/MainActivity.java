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

public class MainActivity extends Activity implements LocationListener {
    private static final int LOCATION_PERMISSION_REQUEST = 1001;

    private LocationManager locationManager;
    private SpeedometerView speedometerView;
    private TextView statusText;
    private TextView detailsText;
    private Location previousLocation;
    private boolean updatesRequested;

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
        if (updatesRequested || !hasLocationPermission()) {
            return;
        }
        if (!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            statusText.setText(R.string.status_gps_disabled);
            speedometerView.clearSpeed();
            return;
        }
        try {
            locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    1000L,
                    0.5f,
                    this,
                    Looper.getMainLooper()
            );
            updatesRequested = true;
            speedometerView.clearSpeed();
            detailsText.setText(R.string.location_details_placeholder);
            statusText.setText(R.string.status_waiting);
        } catch (SecurityException exception) {
            statusText.setText(R.string.status_permission_denied);
        } catch (IllegalArgumentException exception) {
            statusText.setText(R.string.status_unavailable);
            speedometerView.clearSpeed();
        }
    }

    @SuppressLint("MissingPermission")
    private void stopLocationUpdates() {
        if (updatesRequested) {
            locationManager.removeUpdates(this);
            updatesRequested = false;
        }
        previousLocation = null;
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
        float speedKmh = readSpeedKmh(location);
        previousLocation = location;
        speedometerView.setSpeedKmh(speedKmh);
        statusText.setText(R.string.status_active);
        double altitude = location.hasAltitude() ? location.getAltitude() : 0.0;
        float accuracy = location.hasAccuracy() ? location.getAccuracy() : 0.0f;
        detailsText.setText(getString(
                R.string.location_details,
                location.getLatitude(),
                location.getLongitude(),
                altitude,
                accuracy,
                speedKmh,
                speedKmh / 1.852f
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

    @Override
    public void onProviderDisabled(String provider) {
        if (LocationManager.GPS_PROVIDER.equals(provider)) {
            statusText.setText(R.string.status_gps_disabled);
            speedometerView.clearSpeed();
        }
    }

    @Override
    public void onProviderEnabled(String provider) {
        if (LocationManager.GPS_PROVIDER.equals(provider)) {
            statusText.setText(R.string.status_waiting);
        }
    }
}
