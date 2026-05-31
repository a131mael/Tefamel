package aaf.com.br.tefamel.worker;

import android.annotation.SuppressLint;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import com.google.android.gms.location.Geofence;
import com.google.android.gms.location.GeofencingEvent;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.OnFailureListener;
import aaf.com.br.tefamel.beta.R;

public class GeofenceBroadcastReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        GeofencingEvent geofencingEvent = GeofencingEvent.fromIntent(intent);

        if (geofencingEvent.hasError()) {
            // Tratar erros se ocorrerem
            return;
        }

        int geofenceTransition = geofencingEvent.getGeofenceTransition();

        // Verificar se a transição é de entrada (quando entra na área do geofence)
        if (geofenceTransition == Geofence.GEOFENCE_TRANSITION_ENTER) {
            // Identificar o geofence acionado e enviar a notificação
            String geofenceId = geofencingEvent.getTriggeringGeofences().get(0).getRequestId();
            sendNotification(context, geofenceId);
        }
    }

    @SuppressLint("MissingPermission")
    private void sendNotification(Context context, String geofenceId) {
        // Mensagem de acordo com o geofence que foi acionado
        String message = "O veículo está próximo!";
        if (geofenceId.equals("geofence_600m")) {
            message = "O veículo está a 300 metros de distância.";
        } else if (geofenceId.equals("geofence_200m")) {
            message = "O veículo está a 200 metros de distância.";
        } else if (geofenceId.equals("geofence_50m")) {
            message = "O veículo está a 50 metros de distância!";
        }

        // Criar e enviar a notificação
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, "geofence_channel")
                .setContentTitle("Proximidade do Veículo")
                .setContentText(message)
                .setSmallIcon(R.drawable.ic_notifications_black_24dp)  // Você pode usar seu ícone de notificação aqui
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true);

        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(context);
        notificationManager.notify(0, builder.build());
    }
}