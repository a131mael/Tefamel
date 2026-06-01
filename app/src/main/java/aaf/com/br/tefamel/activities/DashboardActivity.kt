package aaf.com.br.tefamel.activities

import aaf.com.br.tefamel.beta.R
import aaf.com.br.tefamel.utils.AppSingleton
import aaf.com.br.tefamel.worker.GeofenceService
import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.view.MenuItem
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.model.LatLng
import com.google.android.material.bottomnavigation.BottomNavigationView

class DashboardActivity : AppCompatActivity() {

    private var minhacoordenada: LatLng? = null
    private val LOCATION_PERMISSION_REQUEST_CODE = 100
    private var fusedLocationClient: FusedLocationProviderClient? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dashboard)
        createNotificationChannel()

        // Permissão de notificações para Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            }
        }

        val bottomNavigationView = findViewById<BottomNavigationView>(R.id.bottomNavigationView)

        // Pais (tipo 3 = USUARIO/ALUNO) não veem a aba de crianças — é para motoristas/admins
        val tipoUsuario = AppSingleton.loggedUser?.tipoMembro ?: 3
        val ehMotoristaOuAdmin = tipoUsuario == 1 || tipoUsuario == 9 ||
                                  tipoUsuario == 2 || tipoUsuario == 6 || tipoUsuario == 10
        bottomNavigationView.menu.findItem(R.id.nav_criancas)?.isVisible = ehMotoristaOuAdmin

        bottomNavigationView.setOnItemSelectedListener { item: MenuItem ->
            when (item.itemId) {
                R.id.navigation_localizacao -> {
                    startActivity(Intent(this, MapActivity::class.java))
                    true
                }
                R.id.navigation_financeiro -> {
                    startActivity(Intent(this, FinanceiroActivity::class.java))
                    true
                }
                R.id.navigation_recados -> {
                    startActivity(Intent(this, ConfiguracoesActivity::class.java))
                    true
                }
                R.id.nav_criancas -> {
                    // Abre a nova tela de listagem de crianças
                    startActivity(Intent(this, ListaCriancasActivity::class.java))
                    true
                }
                else -> false
            }
        }

        // Localização — só pede se ainda não foi decidido pelo utilizador
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            checkLocationServices()
            getCurrentLocation()
        } else if (ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.ACCESS_FINE_LOCATION)) {
            // Utilizador negou antes mas pode pedir novamente
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), LOCATION_PERMISSION_REQUEST_CODE)
        }
        // Se negou permanentemente, não mostra nada — o mapa funciona sem localização do utilizador

        val tvWelcome = findViewById<TextView>(R.id.tvWelcome)
        val tvFilhos = findViewById<TextView>(R.id.tvFilhos)

        // Exibir nome do responsável
        tvWelcome.text = "Bem-vindo, ${AppSingleton.loggedUser.name}"

        // Exibir nomes dos filhos se não forem nulos
        val filhos = listOf(AppSingleton.filho1, AppSingleton.filho2, AppSingleton.filho3, AppSingleton.filho4, AppSingleton.filho5)
        val filhosText = StringBuilder()

        val filhosExistem = filhos.any { it != null }
        if (filhosExistem) {
            filhosText.append("Responsável por:\n")
            filhos.forEach { filho ->
                if (filho != null) {
                    filhosText.append(filho.nomeAluno).append("\n")
                }
            }
        }

        tvFilhos.text = filhosText.toString().trim()
    }

    // ... (restante dos seus métodos getCurrentLocation, createNotificationChannel, etc permanecem iguais)

    private fun getCurrentLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), LOCATION_PERMISSION_REQUEST_CODE)
            return
        }

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        fusedLocationClient?.lastLocation
            ?.addOnSuccessListener { location ->
                if (location != null) {
                    minhacoordenada = LatLng(location.latitude, location.longitude)
                } else {
                    requestNewLocation()
                }
            }
            ?.addOnFailureListener { exception ->
                println("Erro ao obter última localização: ${exception.message}")
            }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) getCurrentLocation()
            // Sem Toast quando negado — o mapa do van funciona sem localização do utilizador
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            val existingChannel = notificationManager.getNotificationChannel("canal_tefa")
            if (existingChannel != null) notificationManager.deleteNotificationChannel("canal_tefa")

            val name: CharSequence = "tefamel"
            val description = "Canal de notificações padrão"
            val importance = NotificationManager.IMPORTANCE_DEFAULT
            val soundUri = Uri.parse("android.resource://${packageName}/raw/chegando")
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val channel = NotificationChannel("canal_tefa", name, importance).apply {
                this.description = description
                setSound(soundUri, audioAttributes)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun requestNewLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return

        val locationRequest = com.google.android.gms.location.LocationRequest.create().apply {
            priority = com.google.android.gms.location.LocationRequest.PRIORITY_HIGH_ACCURACY
            interval = 10000
            fastestInterval = 5000
        }

        val locationCallback = object : com.google.android.gms.location.LocationCallback() {
            override fun onLocationResult(locationResult: com.google.android.gms.location.LocationResult) {
                val location = locationResult.lastLocation
                if (location != null) minhacoordenada = LatLng(location.latitude, location.longitude)
            }
        }
        fusedLocationClient?.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper())
    }

    private fun checkLocationServices() {
        val locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        if (!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            Toast.makeText(this, "Ative os serviços de localização.", Toast.LENGTH_SHORT).show()
        }
    }
}