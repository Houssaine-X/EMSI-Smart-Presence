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
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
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

public class Maps extends FragmentActivity implements OnMapReadyCallback {

    private GoogleMap mMap;
    private static final int LOCATION_PERMISSION_REQUEST_CODE = 1;
    private LatLng userCurrentLocation = null;
    private LocationManager locationManager;
    private LocationListener locationListener;
    private FloatingActionButton directionsButton;
    private Marker selectedMarker = null;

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

        // Check for location permission
        checkLocationPermission();
    }

    private void checkLocationPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            // Permission is not granted, request it
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_REQUEST_CODE);
        } else {
            // Permission already granted, initialize location tracking
            initializeLocationTracking();
        }
    }

    private void initializeLocationTracking() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {

            locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);

            locationListener = new LocationListener() {
                @Override
                public void onLocationChanged(@NonNull Location location) {
                    // Store user's current location for directions
                    userCurrentLocation = new LatLng(location.getLatitude(), location.getLongitude());
                }

                @Override
                public void onStatusChanged(String provider, int status, Bundle extras) {
                }

                @Override
                public void onProviderEnabled(@NonNull String provider) {
                }

                @Override
                public void onProviderDisabled(@NonNull String provider) {
                    Toast.makeText(Maps.this, "Please enable location services for directions",
                            Toast.LENGTH_SHORT).show();
                }
            };

            // Request location updates
            try {
                locationManager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        5000,   // 5 seconds between updates
                        10,     // 10 meters minimum movement
                        locationListener);

                // Also request network provider for faster initial position
                locationManager.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER,
                        5000,
                        10,
                        locationListener);

                // Try to get last known location immediately
                Location lastKnownLocation = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
                if (lastKnownLocation != null) {
                    userCurrentLocation = new LatLng(lastKnownLocation.getLatitude(),
                            lastKnownLocation.getLongitude());
                } else {
                    lastKnownLocation = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
                    if (lastKnownLocation != null) {
                        userCurrentLocation = new LatLng(lastKnownLocation.getLatitude(),
                                lastKnownLocation.getLongitude());
                    }
                }
            } catch (SecurityException e) {
                Toast.makeText(Maps.this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            } catch (Exception e) {
                Toast.makeText(Maps.this, "Error getting location: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                // Permission granted, initialize location tracking
                initializeLocationTracking();
                // If map is already ready, enable my location
                if (mMap != null) {
                    enableMyLocation();
                }
            } else {
                Toast.makeText(this, "Location permission denied. Directions may not work correctly.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    private void enableMyLocation() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            if (mMap != null) {
                try {
                    mMap.setMyLocationEnabled(true);
                } catch (SecurityException e) {
                    Toast.makeText(this, "Error enabling my location: " + e.getMessage(),
                            Toast.LENGTH_SHORT).show();
                }
            }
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
            // Store the selected marker
            selectedMarker = marker;

            // Show the directions button
            directionsButton.setVisibility(View.VISIBLE);

            // Zoom in to the marker
            mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(
                    marker.getPosition(), 18), 300, null);

            // Show marker info
            marker.showInfoWindow();

            return true;
        });

        // Set map click listener to hide the directions button and zoom out
        mMap.setOnMapClickListener(latLng -> {
            // Hide the directions button
            directionsButton.setVisibility(View.GONE);

            // Clear selected marker
            selectedMarker = null;

            // Zoom out to show all markers
            zoomToAllMarkers();
        });

        // Initial zoom to show all markers
        zoomToAllMarkers();

        // Initialize location tracking after map is ready
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            initializeLocationTracking();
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
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Location permission needed for directions", Toast.LENGTH_SHORT).show();
            checkLocationPermission();
            return;
        }

        Uri gmmIntentUri;

        if (userCurrentLocation != null) {
            // Use actual user location as starting point if available
            Toast.makeText(this, "Getting directions to " + marker.getTitle(),
                    Toast.LENGTH_SHORT).show();
            gmmIntentUri = Uri.parse("google.navigation:q=" +
                    marker.getPosition().latitude + "," +
                    marker.getPosition().longitude +
                    "&mode=d");
        } else {
            // No user location, let Google Maps determine starting point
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
                // Fallback to browser if app not installed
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
        // Remove location updates when activity is paused
        if (locationManager != null && locationListener != null) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED) {
                locationManager.removeUpdates(locationListener);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Resume location updates when activity is resumed
        if (locationManager != null && locationListener != null) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED) {
                try {
                    locationManager.requestLocationUpdates(
                            LocationManager.GPS_PROVIDER,
                            5000,
                            10,
                            locationListener);
                    locationManager.requestLocationUpdates(
                            LocationManager.NETWORK_PROVIDER,
                            5000,
                            10,
                            locationListener);
                } catch (SecurityException e) {
                    Toast.makeText(this, "Error resuming location updates: " + e.getMessage(),
                            Toast.LENGTH_SHORT).show();
                }
            }
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        // Clean up location listener
        if (locationManager != null && locationListener != null) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED) {
                locationManager.removeUpdates(locationListener);
            }
        }
    }
}