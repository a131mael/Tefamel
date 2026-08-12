package aaf.com.br.tefamel.utils

import aaf.com.br.tefamel.R
import aaf.com.br.tefamel.activities.*
import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.bottomnavigation.BottomNavigationView

fun AppCompatActivity.configurarNavegacao(
    bottomNav: BottomNavigationView,
    itemActivoMotorista: Int? = null,
    itemActivoPai: Int? = null
) {
    val isMotorista = AppSingleton.loggedUser?.tipoMembro?.let { it == 1 || it == 9 } ?: false

    if (isMotorista) {
        // Menu motorista
        bottomNav.menu.clear()
        menuInflater.inflate(R.menu.bottom_nav_motorista, bottomNav.menu)
        itemActivoMotorista?.let { bottomNav.selectedItemId = it }

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_mot_mapa     -> { startActivity(Intent(this, MapActivity::class.java)); true }
                R.id.nav_mot_criancas -> { startActivity(Intent(this, ListaCriancasActivity::class.java)); true }
                R.id.nav_mot_rota     -> { startActivity(Intent(this, RotaActivity::class.java)); true }
                R.id.nav_mot_config   -> { startActivity(Intent(this, ConfiguracoesActivity::class.java)); true }
                else -> false
            }
        }
    } else {
        // Menu pais (já no layout por defeito)
        itemActivoPai?.let { bottomNav.selectedItemId = it }

        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.navigation_localizacao -> { startActivity(Intent(this, MapActivity::class.java)); true }
                R.id.navigation_financeiro  -> { startActivity(Intent(this, FinanceiroActivity::class.java)); true }
                R.id.navigation_recados     -> { startActivity(Intent(this, ConfiguracoesActivity::class.java)); true }
                R.id.nav_criancas           -> { startActivity(Intent(this, DadosActivity::class.java)); true }
                else -> false
            }
        }
    }
}
