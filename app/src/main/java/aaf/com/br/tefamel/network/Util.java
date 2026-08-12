package aaf.com.br.tefamel.network;

import android.content.Context;

public class Util {

    private static final String ENDPOINT_LOCAL   = "http://192.168.15.19:1717/";
    private static final String ENDPOINT_EXTERNO = "http://api.tefamel.com.br/";
    private static final String REDE_ESCOLA      = "192.168.15.";

    private static Context appContext;

    public static void init(Context context) {
        appContext = context.getApplicationContext();
    }

    public static String getEndPoint() {
        if (appContext != null) {
            try {
                android.net.ConnectivityManager cm = (android.net.ConnectivityManager)
                        appContext.getSystemService(Context.CONNECTIVITY_SERVICE);
                if (cm != null) {
                    android.net.Network network = cm.getActiveNetwork();
                    if (network != null) {
                        android.net.LinkProperties lp = cm.getLinkProperties(network);
                        if (lp != null) {
                            for (android.net.LinkAddress addr : lp.getLinkAddresses()) {
                                String ip = addr.getAddress().getHostAddress();
                                if (ip != null && ip.startsWith(REDE_ESCOLA)) {
                                    return ENDPOINT_LOCAL;
                                }
                            }
                            // Verifica também via rotas (gateway)
                            for (android.net.RouteInfo route : lp.getRoutes()) {
                                if (route.getGateway() != null) {
                                    String gw = route.getGateway().getHostAddress();
                                    if (gw != null && gw.startsWith(REDE_ESCOLA)) {
                                        return ENDPOINT_LOCAL;
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
        return ENDPOINT_EXTERNO;
    }

    public static String getMonitorEndPoint() {
        // monitoramento-escolar só está acessível via tefamel.com.br (nginx → porta 1685)
        // Funciona tanto interna como externamente via Cloudflare
        return "http://tefamel.com.br/";
    }
}
