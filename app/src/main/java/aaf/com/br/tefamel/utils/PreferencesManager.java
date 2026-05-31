package aaf.com.br.tefamel.utils;

import android.content.Context;
import android.content.SharedPreferences;

public class PreferencesManager {

    private static final String PREF_NAME = "AppPreferences3";
    private SharedPreferences sharedPreferences;

    public PreferencesManager(Context context) {
        sharedPreferences = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
    }

    public void salvarDados(String chave, String valor) {
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString(chave, valor);
        editor.apply();
    }

    public String recuperarDados(String chave) {
        return sharedPreferences.getString(chave, null);
    }

    public void limparDados() {
        sharedPreferences.edit().clear().apply();
    }
}
