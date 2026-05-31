package aaf.com.br.tefamel.worker;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.graphics.BitmapFactory;
import androidx.core.app.NotificationCompat;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import aaf.com.br.tefamel.beta.R;

public class MyFirebaseMessagingService extends FirebaseMessagingService {

    @Override
    public void onMessageReceived(RemoteMessage remoteMessage) {
        // Verifique se a mensagem contém uma notificação
        if (remoteMessage.getNotification() != null) {
            String title = remoteMessage.getNotification().getTitle();
            String body = remoteMessage.getNotification().getBody();

            sendNotification(title, body);
        }
    }

    private void sendNotification(String title, String body) {
        // Crie a notificação com o canal
        NotificationCompat.Builder notificationBuilder = new NotificationCompat.Builder(this, "canal_tefa")
                .setSmallIcon(R.drawable.onibus1)  // Ícone da notificação
                .setContentTitle(title)
                .setContentText(body)
                .setAutoCancel(true);  // Fecha a notificação quando o usuário clica

        NotificationManager notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        notificationManager.notify(0, notificationBuilder.build());
    }
}
