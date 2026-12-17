package com.example.umecoverse;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase;
import org.osmdroid.tileprovider.tilesource.TileSourcePolicy;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.util.MapTileIndex;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CollegeMapActivity extends AppCompatActivity {

    private MapView collegeMapView;
    private ExecutorService executor;
    private Marker selectedMarker;

    private static final int GREEN = Color.rgb(22, 163, 74);
    private static final int BLUE = Color.rgb(37, 99, 235);
    private static final int ORANGE = Color.rgb(217, 119, 6);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Configuration.getInstance().load(
                getApplicationContext(),
                getSharedPreferences("osmdroid", MODE_PRIVATE)
        );

        Configuration.getInstance().setUserAgentValue(
                "EcoVerse-UM-StudentProject-1.0"
        );

        setContentView(R.layout.activity_college_map);

        collegeMapView = findViewById(R.id.collegeMapView);
        executor = Executors.newSingleThreadExecutor();

        setupMap();
        loadRecyclingMarkers();
    }

    private void setupMap() {
        String apiKey = BuildConfig.MAPTILER_API_KEY;
        OnlineTileSourceBase tileSource;

        if (apiKey != null && !apiKey.trim().isEmpty()) {
            tileSource = new OnlineTileSourceBase(
                    "MapTilerStreets",
                    0, 19, 256, ".png",
                    new String[]{"https://api.maptiler.com/maps/streets-v2/"},
                    "© OpenStreetMap contributors © MapTiler",
                    new TileSourcePolicy(2, TileSourcePolicy.FLAG_USER_AGENT_MEANINGFUL)
            ) {
                @Override
                public String getTileURLString(long tileIndex) {
                    int z = MapTileIndex.getZoom(tileIndex);
                    int x = MapTileIndex.getX(tileIndex);
                    int y = MapTileIndex.getY(tileIndex);
                    return getBaseUrl() + z + "/" + x + "/" + y + ".png?key=" + apiKey;
                }
            };
        } else {
            tileSource = new OnlineTileSourceBase(
                    "EsriWorldStreetMap",
                    0, 19, 256, ".png",
                    new String[]{"https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/"},
                    "Tiles © Esri",
                    new TileSourcePolicy(2, TileSourcePolicy.FLAG_USER_AGENT_MEANINGFUL)
            ) {
                @Override
                public String getTileURLString(long tileIndex) {
                    int z = MapTileIndex.getZoom(tileIndex);
                    int x = MapTileIndex.getX(tileIndex);
                    int y = MapTileIndex.getY(tileIndex);
                    return getBaseUrl() + z + "/" + y + "/" + x;
                }
            };
        }

        collegeMapView.setTileSource(tileSource);
        collegeMapView.setMultiTouchControls(true);
        collegeMapView.setTilesScaledToDpi(true);

        collegeMapView.getController().setZoom(15.5);
        collegeMapView.getController().setCenter(
                new GeoPoint(3.129, 101.658)
        );
    }

    private void loadRecyclingMarkers() {

        // Confirmed published site coordinates (historical).
        addRecycleMarker(
                "UM Zero Waste Campaign",
                "Recycling Drop-off",
                "Jalan Susur Damansara, near Damansara Gate",
                "Recycling drop-off site",
                "Published site coordinates. Confirm current access.",
                new GeoPoint(3.135868, 101.658026),
                GREEN,
                "♻",
                true
        );

        // Area-level search for historical IRC.
        loadLandmarkMarker(
                "Intelligent Recycling Centre",
                "Historical Recycling Centre",
                "PASUM, Dewan Kuliah A & B",
                "Previously documented for recyclable materials",
                "Historical location. Verify before visiting.",
                "Pusat Asasi Sains Universiti Malaya Kuala Lumpur",
                BLUE,
                "♻"
        );

        // Area-level search for event venue.
        loadLandmarkMarker(
                "KPS Recycling Events",
                "Event Location",
                "Kompleks Perdanasiswa, Universiti Malaya",
                "Recycling buyback events",
                "Event venue only. Check upcoming event dates.",
                "Kompleks Perdanasiswa Universiti Malaya Kuala Lumpur",
                ORANGE,
                "E"
        );
    }

    private void loadLandmarkMarker(
            String name,
            String category,
            String address,
            String materials,
            String status,
            String searchQuery,
            int color,
            String symbol) {

        executor.execute(() -> {
            try {
                GeoPoint point = geocodeLandmark(searchQuery);

                if (point == null) {
                    Log.w("RecycleMap",
                            "No landmark coordinates: " + name);
                    return;
                }

                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        addRecycleMarker(
                                name,
                                category,
                                address,
                                materials,
                                status,
                                point,
                                color,
                                symbol,
                                false
                        );
                    }
                });

            } catch (Exception e) {
                Log.e("RecycleMap",
                        "Failed to locate " + name, e);
            }
        });
    }

    private GeoPoint geocodeLandmark(String searchQuery)
            throws Exception {

        String encoded = URLEncoder.encode(
                searchQuery, "UTF-8"
        );

        String endpoint =
                "https://nominatim.openstreetmap.org/search"
                        + "?q=" + encoded
                        + "&format=json&limit=1";

        HttpURLConnection connection = null;

        try {
            connection = (HttpURLConnection)
                    new URL(endpoint).openConnection();

            connection.setConnectTimeout(12000);
            connection.setReadTimeout(12000);
            connection.setRequestProperty(
                    "User-Agent",
                    "EcoVerse-UM-StudentProject-1.0"
            );

            if (connection.getResponseCode() != 200) {
                return null;
            }

            StringBuilder response = new StringBuilder();

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(
                            connection.getInputStream()
                    ))) {

                String line;
                while ((line = reader.readLine()) != null) {
                    response.append(line);
                }
            }

            JSONArray results = new JSONArray(response.toString());

            if (results.length() == 0) return null;

            JSONObject result = results.getJSONObject(0);

            double lat = result.getDouble("lat");
            double lon = result.getDouble("lon");

            // Only accept landmarks around UM.
            if (lat < 3.10 || lat > 3.15 ||
                    lon < 101.63 || lon > 101.69) {
                return null;
            }

            return new GeoPoint(lat, lon);

        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private void addRecycleMarker(
            String name,
            String category,
            String address,
            String materials,
            String status,
            GeoPoint point,
            int color,
            String symbol,
            boolean exactSite) {

        Marker marker = new Marker(collegeMapView);

        marker.setPosition(point);
        marker.setAnchor(
                Marker.ANCHOR_CENTER,
                Marker.ANCHOR_BOTTOM
        );

        marker.setTitle(name);
        marker.setSnippet(category);
        marker.setIcon(createMarkerIcon(color, symbol, false));

        marker.setOnMarkerClickListener(
                (clickedMarker, mapView) -> {

                    if (selectedMarker != null) {
                        Object oldData = selectedMarker.getRelatedObject();

                        if (oldData instanceof MarkerStyle) {
                            MarkerStyle old = (MarkerStyle) oldData;
                            selectedMarker.setIcon(
                                    createMarkerIcon(
                                            old.color,
                                            old.symbol,
                                            false
                                    )
                            );
                        }
                    }

                    selectedMarker = clickedMarker;

                    clickedMarker.setIcon(
                            createMarkerIcon(color, symbol, true)
                    );

                    mapView.invalidate();

                    mapView.getController().animateTo(
                            clickedMarker.getPosition()
                    );

                    showRecycleDetails(
                            name, category, address,
                            materials, status, point, exactSite
                    );

                    return true;
                }
        );

        marker.setRelatedObject(new MarkerStyle(color, symbol));

        collegeMapView.getOverlays().add(marker);
        collegeMapView.invalidate();
    }

    private static class MarkerStyle {
        int color;
        String symbol;

        MarkerStyle(int color, String symbol) {
            this.color = color;
            this.symbol = symbol;
        }
    }

    private Drawable createMarkerIcon(
            int color, String symbol, boolean selected) {

        final int size = selected ? 144 : 112;

        android.graphics.Bitmap bitmap =
                android.graphics.Bitmap.createBitmap(
                        size, size,
                        android.graphics.Bitmap.Config.ARGB_8888
                );

        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        float cx = size / 2f;
        float cy = size * 0.40f;
        float radius = selected ? 43f : 34f;

        // Shadow
        paint.setColor(Color.argb(55, 0, 0, 0));
        canvas.drawCircle(cx + 2, cy + 5,
                radius + 5, paint);

        // Marker tail
        Path tail = new Path();
        tail.moveTo(cx - 14, cy + radius - 6);
        tail.lineTo(cx, size - 9);
        tail.lineTo(cx + 14, cy + radius - 6);
        tail.close();

        paint.setColor(color);
        canvas.drawPath(tail, paint);

        // Outer white border
        paint.setColor(Color.WHITE);
        canvas.drawCircle(cx, cy, radius + 5, paint);

        // Main green / blue / orange circle
        paint.setColor(color);
        canvas.drawCircle(cx, cy, radius, paint);

        // Inner highlight
        paint.setColor(Color.argb(35, 255, 255, 255));
        canvas.drawCircle(cx - 8, cy - 9,
                radius * 0.48f, paint);

        // Recycling symbol / event symbol
        paint.setColor(Color.WHITE);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(
                android.graphics.Typeface.create(
                        "sans-serif",
                        android.graphics.Typeface.BOLD
                )
        );

        paint.setTextSize(selected ? 48 : 39);
        canvas.drawText(symbol, cx, cy + 13, paint);

        return new android.graphics.drawable.BitmapDrawable(
                getResources(), bitmap
        );
    }

    private void showRecycleDetails(
            String name,
            String category,
            String address,
            String materials,
            String status,
            GeoPoint point,
            boolean exactSite) {

        String message =
                "📍 " + address
                        + "\n\n♻️ Category: " + category
                        + "\n\nMaterials / Activity: " + materials
                        + "\n\nℹ️ " + status
                        + (exactSite
                        ? "\n\nPin uses published site coordinates."
                        : "\n\nPin represents the landmark area, "
                        + "not the exact recycling bin.");

        new AlertDialog.Builder(this)
                .setTitle(name)
                .setMessage(message)
                .setNegativeButton(
                        "Close",
                        (dialog, which) -> dialog.dismiss()
                )
                .setPositiveButton(
                        "Get Directions",
                        (dialog, which) -> {
                            if (exactSite) {
                                openDirections(point);
                            } else {
                                openLandmarkSearch(name, address);
                            }
                        }
                )
                .show();
    }

    private void openLandmarkSearch(
            String name, String address) {

        try {
            String query = URLEncoder.encode(
                    name + " " + address, "UTF-8"
            );

            Uri uri = Uri.parse(
                    "https://www.google.com/maps/search/?api=1&query="
                            + query
            );

            startActivity(new Intent(Intent.ACTION_VIEW, uri));

        } catch (Exception e) {
            Toast.makeText(
                    this,
                    "Unable to open map search",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private void openDirections(GeoPoint location) {

        String destination = String.format(
                Locale.US,
                "%.7f,%.7f",
                location.getLatitude(),
                location.getLongitude()
        );

        Uri uri = Uri.parse(
                "https://www.google.com/maps/dir/?api=1&destination="
                        + destination
        );

        try {
            startActivity(
                    new Intent(Intent.ACTION_VIEW, uri)
            );

        } catch (ActivityNotFoundException e) {
            Toast.makeText(
                    this,
                    "No maps app or browser available",
                    Toast.LENGTH_LONG
            ).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (collegeMapView != null) {
            collegeMapView.onResume();
        }
    }

    @Override
    protected void onPause() {
        if (collegeMapView != null) {
            collegeMapView.onPause();
        }

        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (executor != null) executor.shutdownNow();

        if (collegeMapView != null) {
            collegeMapView.onDetach();
        }

        super.onDestroy();
    }
}