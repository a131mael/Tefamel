package aaf.com.br.tefamel.worker;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import androidx.core.app.NotificationCompat;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import aaf.com.br.tefamel.R;
import aaf.com.br.tefamel.network.LoginService;
import aaf.com.br.tefamel.network.RetrofitClient;
import aaf.com.br.tefamel.network.Util;
import aaf.com.br.tefamel.utils.AppSingleton;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MyFirebaseMessagingService extends FirebaseMessagingService {

    @Override
    public void onNewToken(String token) {
        super.onNewToken(token);
        Log.d("FCM", "Novo token gerado: " + token);
        // Guarda em SharedPreferences para ser enviado no próximo login
        getSharedPreferences("fcm_prefs", MODE_PRIVATE)
                .edit().putString("pending_token", token).apply();
        // Se já tem utilizador logado, envia imediatamente
        if (AppSingleton.loggedUser != null && AppSingleton.loggedUser.getId() != null) {
            enviarToken(token, AppSingleton.loggedUser.getId());
        }
    }

    public static void enviarTokenPendente(android.content.Context context, Long memberId) {
        String token = context.getSharedPreferences("fcm_prefs", MODE_PRIVATE)
                .getString("pending_token", null);
        if (token != null && memberId != null) {
            Log.d("FCM", "Enviando token pendente para id=" + memberId);
            new MyFirebaseMessagingService().enviarToken(token, memberId);
        }
    }

    private void enviarToken(String token, Long memberId) {
        com.google.gson.JsonObject body = new com.google.gson.JsonObject();
        body.addProperty("tokenFCM", token);
        LoginService service = RetrofitClient.getClient(Util.getEndPoint()).create(LoginService.class);
        service.atualizarToken(memberId, body).enqueue(new Callback<com.google.gson.JsonElement>() {
            @Override public void onResponse(Call<com.google.gson.JsonElement> call, Response<com.google.gson.JsonElement> r) {
                Log.d("FCM", "Token enviado: " + r.code());
            }
            @Override public void onFailure(Call<com.google.gson.JsonElement> call, Throwable t) {
                Log.w("FCM", "Falha: " + t.getMessage());
            }
        });
    }

    @Override
    public void onMessageReceived(RemoteMessage remoteMessage) {
        if (remoteMessage.getNotification() != null) {
            sendNotification(remoteMessage.getNotification().getTitle(), remoteMessage.getNotification().getBody());
        }
    }

    private void sendNotification(String title, String body) {
        criarCanalSeNecessario();
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, "canal_tefa")
                .setSmallIcon(R.drawable.onibus1)
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true);
        ((NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE)).notify(0, builder.build());
    }

    private void criarCanalSeNecessario() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm.getNotificationChannel("canal_tefa") != null) return;
        NotificationChannel channel = new NotificationChannel(
                "canal_tefa", "Alertas de chegada", NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("Notificações da van escolar");
        nm.createNotificationChannel(channel);
    }
}
