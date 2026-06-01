package aaf.com.br.tefamel.network;

import android.content.Context;
import android.net.wifi.WifiManager;
import android.text.format.Formatter;

public class Util {

    // URL externa via Cloudflare Tunnel (funciona em qualquer rede)
    private static final String ENDPOINT_EXTERNO = "http://api.tefamel.com.br/";

    // URL da rede local da escola (mais rápido quando estiver na escola)
    private static final String ENDPOINT_LOCAL   = "http://192.168.15.19:1717/";

    // Prefixo do gateway da rede da escola
    private static final String GATEWAY_ESCOLA   = "192.168.15.";

    // Contexto guardado no arranque (via init)
    private static Context appContext = null;

    /** Chamar uma vez no LoginActivity.onCreate() */
    public static void init(Context context) {
        appContext = context.getApplicationContext();
    }

    /**
     * Devolve o endpoint correcto:
     * - Na rede local da escola (gateway 192.168.15.x) → usa IP local
     * - Qualquer outra rede → usa Cloudflare Tunnel
     */
    public static String getEndPoint() {
        if (appContext != null) {
            try {
                WifiManager wm = (WifiManager) appContext
                        .getSystemService(Context.WIFI_SERVICE);
                if (wm != null && wm.isWifiEnabled()) {
                    int gatewayIp = wm.getDhcpInfo().gateway;
                    String gateway = Formatter.formatIpAddress(gatewayIp);
                    if (gateway != null && gateway.startsWith(GATEWAY_ESCOLA)) {
                        return ENDPOINT_LOCAL;
                    }
                }
            } catch (Exception ignored) {}
        }
        return ENDPOINT_EXTERNO;
    }
}
