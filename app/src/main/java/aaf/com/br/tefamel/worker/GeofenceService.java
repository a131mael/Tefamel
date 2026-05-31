package aaf.com.br.tefamel.worker;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.os.Build;
import android.util.Log;

import androidx.annotation.RequiresApi;
import com.google.android.gms.location.Geofence;
import com.google.android.gms.location.GeofencingClient;
import com.google.android.gms.location.GeofencingRequest;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import java.util.ArrayList;
import java.util.List;

public class GeofenceService {

    public static void addGeofences(Context context, double latitude, double longitude) {
        // Criar geofences com diferentes distâncias
        Geofence geofence300m = new Geofence.Builder()
                .setRequestId("geofence_300m")
                .setCircularRegion(latitude, longitude, 600) // 600 metros
                .setExpirationDuration(Geofence.NEVER_EXPIRE)
                .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER)
                .build();

        Geofence geofence200m = new Geofence.Builder()
                .setRequestId("geofence_200m")
                .setCircularRegion(latitude, longitude, 300) // 300 metros
                .setExpirationDuration(Geofence.NEVER_EXPIRE)
                .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER)
                .build();

        Geofence geofence50m = new Geofence.Builder()
                .setRequestId("geofence_50m")
                .setCircularRegion(latitude, longitude, 50) // 50 metros
                .setExpirationDuration(Geofence.NEVER_EXPIRE)
                .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER)
                .build();

        // Adicionar os geofences
        GeofencingRequest geofencingRequest = new GeofencingRequest.Builder()
                .addGeofence(geofence300m)
                .addGeofence(geofence200m)
                .addGeofence(geofence50m)
                .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
                .build();

        // Intent para o GeofenceBroadcastReceiver
        Intent intent = new Intent(context, GeofenceBroadcastReceiver.class);
        PendingIntent geofencePendingIntent = PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        // Obter GeofencingClient
        GeofencingClient geofencingClient = LocationServices.getGeofencingClient(context);

        // Remover geofences existentes antes de adicionar novos
        geofencingClient.removeGeofences(geofencePendingIntent)
                .addOnSuccessListener(aVoid -> {
                    // Remoção bem-sucedida, agora adicione os novos geofences
                    Log.d("Geofence", "Geofences removidos com sucesso!");
                    geofencingClient.addGeofences(geofencingRequest, geofencePendingIntent)
                            .addOnSuccessListener(aVoid1 -> {
                                // Sucesso: Geofences foram adicionados
                                Log.d("Geofence", "Geofences adicionados com sucesso!");
                            })
                            .addOnFailureListener(e -> {
                                // Falha: Tratar erro ao adicionar os geofences
                                Log.e("Geofence", "Falha ao adicionar os geofences: " + e.getMessage());
                            });
                })
                .addOnFailureListener(e -> {
                    // Falha ao remover os geofences, trata o erro
                    Log.e("Geofence", "Falha ao remover os geofences: " + e.getMessage());
                    // Se falhar ao remover, ainda tenta adicionar os novos geofences
                    geofencingClient.addGeofences(geofencingRequest, geofencePendingIntent)
                            .addOnSuccessListener(aVoid -> {
                                Log.d("Geofence", "Geofences adicionados com sucesso!");
                            })
                            .addOnFailureListener(ex -> {
                                Log.e("Geofence", "Falha ao adicionar os geofences: " + ex.getMessage());
                            });
                });
    }
}
