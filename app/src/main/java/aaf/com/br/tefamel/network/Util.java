package aaf.com.br.tefamel.network;

public class Util {

    private static String endPoint = "http://tefamel.ddns.net:1717/";
    private static String  endPointLocal = "http://192.168.15.19:1717/";

    private final static boolean usoLocal = false;

    public static String getEndPoint(){
        if(usoLocal){
            return endPointLocal;
        }else{
            return endPoint;
        }
    }

}
