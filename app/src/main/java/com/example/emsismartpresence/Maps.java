package com.example.emsismartpresence;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.LatLngBounds;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

public class Maps extends FragmentActivity implements OnMapReadyCallback, LocationListener {

    private GoogleMap mMap;
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1;
    private LatLng userCurrentLocation = null;
    private LocationManager locationManager;
    private LocationListener locationListener;
    private FloatingActionButton directionsButton;
    private Marker selectedMarker = null;
    private AlertDialog locationServicesDialog; // Keep reference to dismiss it
    private boolean isLocationTrackingInitialized = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_maps);

        // Get the directions button reference
        directionsButton = findViewById(R.id.fab_directions);

        // Initially hide the directions button
        directionsButton.setVisibility(View.GONE);

        // Set click listener for directions button
        directionsButton.setOnClickListener(view -> {
            if (selectedMarker != null) {
                showDirectionsOption(selectedMarker);
            }
        });

        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.map);
        assert mapFragment != null;
        mapFragment.getMapAsync(this);

        // Check for location permission and services
        checkLocationPermissionAndServices();
    }

    private void checkLocationPermissionAndServices() {
        // Check for both FINE and COARSE location permissions (Android 12+ compatibility)
        boolean hasFineLocation = ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean hasCoarseLocation = ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;

        if (!hasFineLocation && !hasCoarseLocation) {
            // No location permissions granted, request them
            ActivityCompat.requestPermissions(this,
                    new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    },
                    LOCATION_PERMISSION_REQUEST_CODE);
        } else {
            // At least one permission granted, now check if location services are enabled
            checkLocationServices();
        }
    }

    private void checkLocationServices() {
        LocationManager locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);

        boolean gpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
        boolean networkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER);

        Log.d("Maps", "GPS enabled: " + gpsEnabled + ", Network enabled: " + networkEnabled);

        if (!gpsEnabled && !networkEnabled) {
            // No location services enabled - prompt user (only if dialog not already showing)
            if (locationServicesDialog == null || !locationServicesDialog.isShowing()) {
                showLocationServicesDialog();
            }
        } else {
            // At least one location service is enabled
            // Dismiss any existing dialog
            if (locationServicesDialog != null && locationServicesDialog.isShowing()) {
                locationServicesDialog.dismiss();
            }

            Toast.makeText(this, "Location services available", Toast.LENGTH_SHORT).show();

            // Only initialize if not already done
            if (!isLocationTrackingInitialized) {
                initializeLocationTracking();
            }
        }
    }

    private void showLocationServicesDialog() {
        // Create custom dialog with themed layout
        AlertDialog.Builder builder = new AlertDialog.Builder(this, R.style.CustomDialogTheme);

        // Inflate custom layout
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_location_services, null);
        builder.setView(dialogView);

        // Get references to views
        TextView titleText = dialogView.findViewById(R.id.dialog_title);
        TextView messageText = dialogView.findViewById(R.id.dialog_message);
        Button positiveButton = dialogView.findViewById(R.id.btn_positive);
        Button negativeButton = dialogView.findViewById(R.id.btn_negative);
        ImageView iconView = dialogView.findViewById(R.id.dialog_icon);

        // Set content
        titleText.setText("Location Services Required");
        messageText.setText("This app needs location services for directions. Would you like to enable location services?");

        // Create dialog
        locationServicesDialog = builder.create();

        // Set button actions
        positiveButton.setOnClickListener(v -> {
            Intent intent = new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS);
            startActivity(intent);
            locationServicesDialog.dismiss();
        });

        negativeButton.setOnClickListener(v -> {
            Toast.makeText(Maps.this, "You can still use the app, but directions may not work optimally",
                    Toast.LENGTH_LONG).show();
            locationServicesDialog.dismiss();
        });

        // Make dialog non-cancelable
        locationServicesDialog.setCancelable(false);

        // Show dialog
        locationServicesDialog.show();
    }

    private void initializeLocationTracking() {
        Log.d("Maps", "initializeLocationTracking() called");

        boolean hasFineLocation = ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean hasCoarseLocation = ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;

        if (hasFineLocation || hasCoarseLocation) {
            locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);

            // Create location listener (don't assign to this.locationListener since we implement LocationListener)
            locationListener = new LocationListener() {
                @Override
                public void onLocationChanged(@NonNull Location location) {
                    Log.d("Maps", "Inner LocationListener - Location changed: " + location.getLatitude() + ", " + location.getLongitude());
                    userCurrentLocation = new LatLng(location.getLatitude(), location.getLongitude());
                    Toast.makeText(Maps.this, "Location updated!", Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onStatusChanged(String provider, int status, Bundle extras) {
                    Log.d("Maps", "Location provider status changed: " + provider + " status: " + status);
                }

                @Override
                public void onProviderEnabled(@NonNull String provider) {
                    Log.d("Maps", "Location provider enabled: " + provider);
                    Toast.makeText(Maps.this, "Location services enabled", Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onProviderDisabled(@NonNull String provider) {
                    Log.d("Maps", "Location provider disabled: " + provider);
                    Toast.makeText(Maps.this, "Location provider disabled: " + provider,
                            Toast.LENGTH_SHORT).show();
                    // Recheck location services when a provider is disabled
                    checkLocationServices();
                }
            };

            // Check what providers are available
            boolean gpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
            boolean networkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER);

            Log.d("Maps", "GPS enabled: " + gpsEnabled + ", Network enabled: " + networkEnabled);

            // Request location updates
            try {
                if (gpsEnabled) {
                    Log.d("Maps", "Requesting GPS updates");
                    locationManager.requestLocationUpdates(
                            LocationManager.GPS_PROVIDER, 5000, 10, locationListener);
                }

                if (networkEnabled) {
                    Log.d("Maps", "Requesting Network updates");
                    locationManager.requestLocationUpdates(
                            LocationManager.NETWORK_PROVIDER, 5000, 10, locationListener);
                }

                // Try to get last known location immediately
                Location lastKnownLocation = null;
                if (gpsEnabled) {
                    lastKnownLocation = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
                    Log.d("Maps", "Last GPS location: " + (lastKnownLocation != null ? "Found" : "Null"));
                }

                if (lastKnownLocation == null && networkEnabled) {
                    lastKnownLocation = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
                    Log.d("Maps", "Last Network location: " + (lastKnownLocation != null ? "Found" : "Null"));
                }

                if (lastKnownLocation != null) {
                    userCurrentLocation = new LatLng(lastKnownLocation.getLatitude(),
                            lastKnownLocation.getLongitude());
                    Toast.makeText(this, "Using last known location", Toast.LENGTH_SHORT).show();
                }

                isLocationTrackingInitialized = true;

            } catch (SecurityException e) {
                Log.e("Maps", "SecurityException: " + e.getMessage());
                Toast.makeText(Maps.this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Log.e("Maps", "Exception: " + e.getMessage());
                Toast.makeText(Maps.this, "Error getting location: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        Log.d("Maps", "Permission result received");

        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            boolean hasAnyLocationPermission = false;

            // Check if any location permission was granted
            for (int i = 0; i < permissions.length; i++) {
                Log.d("Maps", "Permission: " + permissions[i] + " Result: " +
                        (grantResults[i] == PackageManager.PERMISSION_GRANTED ? "GRANTED" : "DENIED"));

                if ((permissions[i].equals(Manifest.permission.ACCESS_FINE_LOCATION) ||
                        permissions[i].equals(Manifest.permission.ACCESS_COARSE_LOCATION)) &&
                        grantResults[i] == PackageManager.PERMISSION_GRANTED) {
                    hasAnyLocationPermission = true;
                }
            }

            if (hasAnyLocationPermission) {
                Log.d("Maps", "Location permission granted - checking services");
                Toast.makeText(this, "Permission granted! Checking location services...", Toast.LENGTH_SHORT).show();

                checkLocationServices();

                // If map is already ready, enable my location
                if (mMap != null) {
                    enableMyLocation();
                }
            } else {
                Log.d("Maps", "Location permission denied");
                Toast.makeText(this, "Location permission denied. You can still use the app, but directions may not work optimally.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        Log.d("Maps", "onResume() called");

        // Always check location services when resuming (user might have changed settings)
        LocationManager locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        boolean gpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
        boolean networkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER);

        Log.d("Maps", "onResume - GPS: " + gpsEnabled + ", Network: " + networkEnabled);

        // If location services are now available and we have permission
        boolean hasFineLocation = ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean hasCoarseLocation = ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;

        if ((hasFineLocation || hasCoarseLocation)) {
            if ((gpsEnabled || networkEnabled)) {
                // Dismiss dialog if it's showing
                if (locationServicesDialog != null && locationServicesDialog.isShowing()) {
                    locationServicesDialog.dismiss();
                    Toast.makeText(this, "Location services detected!", Toast.LENGTH_SHORT).show();
                }

                // Initialize or restart location tracking
                if (!isLocationTrackingInitialized) {
                    initializeLocationTracking();
                } else {
                    // Restart location updates
                    restartLocationUpdates();
                }
            } else {
                // No location services - show dialog if not already showing
                if (locationServicesDialog == null || !locationServicesDialog.isShowing()) {
                    checkLocationServices();
                }
            }
        }
    }

    private void restartLocationUpdates() {
        if (locationManager != null && locationListener != null) {
            boolean hasFineLocation = ContextCompat.checkSelfPermission(this,
                    Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
            boolean hasCoarseLocation = ContextCompat.checkSelfPermission(this,
                    Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;

            if (hasFineLocation || hasCoarseLocation) {
                try {
                    // Remove old updates first
                    locationManager.removeUpdates(locationListener);

                    // Add new updates
                    if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                        locationManager.requestLocationUpdates(
                                LocationManager.GPS_PROVIDER, 5000, 10, locationListener);
                    }
                    if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                        locationManager.requestLocationUpdates(
                                LocationManager.NETWORK_PROVIDER, 5000, 10, locationListener);
                    }
                } catch (SecurityException e) {
                    Toast.makeText(this, "Error restarting location updates: " + e.getMessage(),
                            Toast.LENGTH_SHORT).show();
                }
            }
        }
    }

    private void enableMyLocation() {
        Log.d("Maps", "enableMyLocation() called");

        boolean hasFineLocation = ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean hasCoarseLocation = ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;

        Log.d("Maps", "Fine location: " + hasFineLocation + ", Coarse location: " + hasCoarseLocation);

        if (hasFineLocation || hasCoarseLocation) {
            if (mMap != null) {
                try {
                    Log.d("Maps", "Setting myLocationEnabled = true");
                    mMap.setMyLocationEnabled(true);
                    Toast.makeText(this, "My Location enabled on map", Toast.LENGTH_SHORT).show();
                } catch (SecurityException e) {
                    Log.e("Maps", "SecurityException: " + e.getMessage());
                    Toast.makeText(this, "Error enabling my location: " + e.getMessage(),
                            Toast.LENGTH_SHORT).show();
                }
            } else {
                Log.d("Maps", "Map is null - cannot enable location");
            }
        } else {
            Log.d("Maps", "No location permissions available");
        }
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;

        // Enable "My Location" layer right after map is ready
        enableMyLocation();

        // Define EMSI center locations
        LatLng emsiCasablanca = new LatLng(33.5893, -7.6053);
        LatLng emsiRabat = new LatLng(34.020882, -6.841650);
        LatLng emsiMarrakech = new LatLng(31.6300, -8.0089);

        // Add markers
        Marker casablancaMarker = mMap.addMarker(new MarkerOptions()
                .position(emsiCasablanca)
                .title("EMSI Casablanca"));
        Marker rabatMarker = mMap.addMarker(new MarkerOptions()
                .position(emsiRabat)
                .title("EMSI Rabat"));
        Marker marrakechMarker = mMap.addMarker(new MarkerOptions()
                .position(emsiMarrakech)
                .title("EMSI Marrakech"));

        // Set a marker click listener for zooming and showing directions button
        mMap.setOnMarkerClickListener(marker -> {
            selectedMarker = marker;
            directionsButton.setVisibility(View.VISIBLE);
            mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(
                    marker.getPosition(), 18), 300, null);
            marker.showInfoWindow();
            return true;
        });

        // Set map click listener to hide the directions button and zoom out
        mMap.setOnMapClickListener(latLng -> {
            directionsButton.setVisibility(View.GONE);
            selectedMarker = null;
            zoomToAllMarkers();
        });

        // Initial zoom to show all markers
        zoomToAllMarkers();

        // Check location services after map is ready
        boolean hasFineLocation = ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean hasCoarseLocation = ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;

        if (hasFineLocation || hasCoarseLocation) {
            checkLocationServices();
        }
    }

    private void zoomToAllMarkers() {
        LatLngBounds.Builder builder = new LatLngBounds.Builder();
        builder.include(new LatLng(33.5893, -7.6053)); // Casablanca
        builder.include(new LatLng(34.020882, -6.841650)); // Rabat
        builder.include(new LatLng(31.6300, -8.0089)); // Marrakech

        LatLngBounds bounds = builder.build();
        int padding = 100;
        mMap.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, padding));
    }

    private void showDirectionsOption(final Marker marker) {
        boolean hasFineLocation = ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean hasCoarseLocation = ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;

        if (!hasFineLocation && !hasCoarseLocation) {
            Toast.makeText(this, "Location permission needed for directions", Toast.LENGTH_SHORT).show();
            checkLocationPermissionAndServices();
            return;
        }

        Uri gmmIntentUri;

        if (userCurrentLocation != null) {
            Toast.makeText(this, "Getting directions to " + marker.getTitle(),
                    Toast.LENGTH_SHORT).show();
            gmmIntentUri = Uri.parse("google.navigation:q=" +
                    marker.getPosition().latitude + "," +
                    marker.getPosition().longitude +
                    "&mode=d");
        } else {
            Toast.makeText(this, "No current location detected. Using default starting point.",
                    Toast.LENGTH_SHORT).show();
            gmmIntentUri = Uri.parse("google.navigation:q=" +
                    marker.getPosition().latitude + "," +
                    marker.getPosition().longitude);
        }

        Intent mapIntent = new Intent(Intent.ACTION_VIEW, gmmIntentUri);
        mapIntent.setPackage("com.google.android.apps.maps");

        try {
            if (mapIntent.resolveActivity(getPackageManager()) != null) {
                startActivity(mapIntent);
            } else {
                Toast.makeText(this, "Google Maps app is not installed", Toast.LENGTH_SHORT).show();
                Uri browserUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=" +
                        marker.getPosition().latitude + "," + marker.getPosition().longitude);
                Intent browserIntent = new Intent(Intent.ACTION_VIEW, browserUri);
                startActivity(browserIntent);
            }
        } catch (Exception e) {
            Toast.makeText(this, "Error launching maps: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (locationManager != null && locationListener != null) {
            boolean hasFineLocation = ContextCompat.checkSelfPermission(this,
                    Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
            boolean hasCoarseLocation = ContextCompat.checkSelfPermission(this,
                    Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;

            if (hasFineLocation || hasCoarseLocation) {
                locationManager.removeUpdates(locationListener);
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        // Dismiss dialog if showing
        if (locationServicesDialog != null && locationServicesDialog.isShowing()) {
            locationServicesDialog.dismiss();
        }

        // Clean up location listener
        if (locationManager != null && locationListener != null) {
            boolean hasFineLocation = ContextCompat.checkSelfPermission(this,
                    Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
            boolean hasCoarseLocation = ContextCompat.checkSelfPermission(this,
                    Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;

            if (hasFineLocation || hasCoarseLocation) {
                locationManager.removeUpdates(locationListener);
            }
        }
    }

    // This is called when the class implements LocationListener directly
    @Override
    public void onLocationChanged(@NonNull Location location) {
        Log.d("Maps", "Direct LocationListener - Location changed: " + location.getLatitude() + ", " + location.getLongitude());
        userCurrentLocation = new LatLng(location.getLatitude(), location.getLongitude());
        Toast.makeText(this, "Location updated: " + location.getLatitude() + ", " + location.getLongitude(), Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {
        // Required by LocationListener interface
    }

    @Override
    public void onProviderEnabled(@NonNull String provider) {
        // Required by LocationListener interface
    }

    @Override
    public void onProviderDisabled(@NonNull String provider) {
        // Required by LocationListener interface
    }
}