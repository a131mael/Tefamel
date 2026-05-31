package aaf.com.br.tefamel.worker;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;


import com.google.android.gms.maps.model.LatLng;

import java.util.List;

import aaf.com.br.tefamel.activities.MapActivity;
import aaf.com.br.tefamel.models.Coordenada;

public class ProximityWorker extends Worker {

    private static final String CHANNEL_ID = "proximity_channel";
    private static final double PROXIMITY_THRESHOLD_1 = 300.0; // 300 meters
    private static final double PROXIMITY_THRESHOLD_2 = 200.0; // 200 meters
    private static final double PROXIMITY_THRESHOLD_3 = 50.0;  // 50 meters

    public ProximityWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
        createNotificationChannel(context);
    }

    @NonNull
    @Override
    public Result doWork() {
        // Simulate fetching user location and vehicle route (Replace with actual logic)
        LatLng userLocation = new LatLng(-23.55052, -46.633308); // Example: User location (São Paulo)
        List<Coordenada> vehicleRoute = fetchVehicleRoute();

        if (vehicleRoute != null) {
            for (Coordenada coord : vehicleRoute) {
                double distance = calculateDistance(userLocation, coord.getLat(), coord.getLon());
                if (distance <= PROXIMITY_THRESHOLD_1) {
                    sendNotification("O carro está a menos de 300 metros!");
                } else if (distance <= PROXIMITY_THRESHOLD_2) {
                    sendNotification("O carro está a menos de 200 metros!");
                } else if (distance <= PROXIMITY_THRESHOLD_3) {
                    sendNotification("O carro está a menos de 50 metros!");
                }
            }
        }

        return Result.success();
    }

    private List<Coordenada> fetchVehicleRoute() {
        // Implement Retrofit call or local database fetch to get vehicle coordinates.
        // Example: Replace this with the actual method to fetch coordinates.
        return null;
    }

    private double calculateDistance(LatLng userLocation, double vehicleLat, double vehicleLon) {
        double earthRadius = 6371000; // in meters

        double userLatRad = Math.toRadians(userLocation.latitude);
        double vehicleLatRad = Math.toRadians(vehicleLat);
        double deltaLat = Math.toRadians(vehicleLat - userLocation.latitude);
        double deltaLon = Math.toRadians(vehicleLon - userLocation.longitude);

        double a = Math.sin(deltaLat / 2) * Math.sin(deltaLat / 2) +
                Math.cos(userLatRad) * Math.cos(vehicleLatRad) *
                        Math.sin(deltaLon / 2) * Math.sin(deltaLon / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return earthRadius * c; // Distance in meters
    }

    private void sendNotification(String message) {
        NotificationManager notificationManager =
                (NotificationManager) getApplicationContext().getSystemService(Context.NOTIFICATION_SERVICE);

        Intent intent = new Intent(getApplicationContext(), MapActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                getApplicationContext(),
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder notificationBuilder = new NotificationCompat.Builder(getApplicationContext(), CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("Proximidade do Veículo")
                .setContentText(message)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
                .setAutoCancel(true);

        if (notificationManager != null) {
            notificationManager.notify((int) System.currentTimeMillis(), notificationBuilder.build());
        }
    }

    private void createNotificationChannel(Context context) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            NotificationManager notificationManager =
                    (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

            if (notificationManager != null) {
                NotificationChannel channel = new NotificationChannel(
                        CHANNEL_ID,
                        "Proximity Notifications",
                        NotificationManager.IMPORTANCE_HIGH
                );
                channel.setDescription("Notificações de proximidade do veículo");
                notificationManager.createNotificationChannel(channel);
            }
        }
    }
}