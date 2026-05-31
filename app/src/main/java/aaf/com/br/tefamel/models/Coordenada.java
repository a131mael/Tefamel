package aaf.com.br.tefamel.models;

import android.os.Build;

import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;

public class Coordenada implements Comparable{

    private double lat;
    private double lon;

    private int status_online;

    private String data;

    private int velocidade;

    public double getLat() {
        return lat;
    }

    public void setLat(double lat) {
        this.lat = lat;
    }

    public double getLon() {
        return lon;
    }

    public void setLon(double lon) {
        this.lon = lon;
    }

    public int getStatus_online() {
        return status_online;
    }

    public void setStatus_online(int status_online) {
        this.status_online = status_online;
    }

    public String getData() {
        return data;
    }

    public void setData(String data) {
        this.data = data;
    }

    public int getVelocidade() {
        return velocidade;
    }

    public void setVelocidade(int velocidade) {
        this.velocidade = velocidade;
    }

    @Override
    public boolean equals(@Nullable Object obj) {
        if(this.lat == ((Coordenada)obj).getLat()){
            if(this.lon == ((Coordenada)obj).getLon()){


                if(  ((Coordenada)obj).getData().equals(this.data)  ){
                    return true;
                }
            }
        }
        return super.equals(obj);
    }

    @RequiresApi(api = Build.VERSION_CODES.O)
    @Override
    public int compareTo(Object o) {
        try {
            String d1 = this.data.replaceAll("T","-");
            String d2 = (((Coordenada)o).data).replaceAll("T","-");
            SimpleDateFormat formato = new SimpleDateFormat("yyyy-MM-dd-hh:mm:ss");
            Date data1 = formato.parse(d1);
            Date data2 = formato.parse(d2);

            if(data1.compareTo(data2) < 0){
                return -1;
            }else if(data1.compareTo(data2) > 0){
                return 1;
            }

        } catch (ParseException e) {
            throw new RuntimeException(e);

        }


        return 0;
    }



}
