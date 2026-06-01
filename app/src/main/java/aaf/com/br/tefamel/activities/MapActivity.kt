package aaf.com.br.tefamel.activities

import aaf.com.br.tefamel.beta.R
import aaf.com.br.tefamel.models.Carro
import aaf.com.br.tefamel.models.Coordenada
import aaf.com.br.tefamel.network.AuthResponse
import aaf.com.br.tefamel.network.AuthService
import aaf.com.br.tefamel.network.CarLocationService
import aaf.com.br.tefamel.network.LoginService
import aaf.com.br.tefamel.network.RetrofitClient
import aaf.com.br.tefamel.network.Util
import aaf.com.br.tefamel.utils.AppSingleton
import aaf.com.br.tefamel.worker.GeofenceService
import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.fragment.app.FragmentActivity
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.model.*
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.*
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.net.InetAddress
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.security.AccessControlContext

class MapActivity : FragmentActivity(), OnMapReadyCallback {
    private var mapView: MapView? = null
    private var mMap: GoogleMap? = null
    private var handler: Handler? = null
    private var locationUpdater: Runnable? = null
    private val vehicleMarkers = HashMap<String, Marker?>()

    private val latitude = -27.6457
    private val longitude = -48.6692

    // Ponto central de controle do estado do veículo
    private var carro1: Carro? = null

    private lateinit var fusedLocationClient: FusedLocationProviderClient

    private val LOCATION_PERMISSION_REQUEST_CODE = 100

    // Formatos de tempo
    private val TIME_FORMAT_DATA = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
    private val TIME_FORMAT_TIME = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val TIME_FORMAT_MINUTES = SimpleDateFormat("yyyy-MM-dd-HH-mm", Locale.getDefault())

    // Variável mantida por estrutura, mas não usada no fluxo principal
    private val historicoStopPontos = mutableMapOf<String, MutableList<Pair<LatLng, String>>>()


    override fun onCreate(savedInstanceState: Bundle?) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)

        super.onCreate(savedInstanceState)

        // ── 1. Verificar Google Play Services (necessário para Maps e Location) ──
        val playAvail = com.google.android.gms.common.GoogleApiAvailability.getInstance()
            .isGooglePlayServicesAvailable(this)
        if (playAvail != com.google.android.gms.common.ConnectionResult.SUCCESS) {
            mostrarErro("Google Play Services não disponível (código $playAvail). Actualiza o Google Play Services e tenta novamente.")
            return
        }

        try {
            setContentView(R.layout.activity_map)
        } catch (e: Exception) {
            mostrarErro("Erro ao carregar o mapa: ${e.message}")
            return
        }

        // ── 2. Verificar permissão de localização ──
        val permGranted = ActivityCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val permDeniedPermanently = !permGranted &&
            !ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.ACCESS_FINE_LOCATION)

        if (permDeniedPermanently) {
            // Permissão negada permanentemente — mostrar dialog para ir às Definições
            android.app.AlertDialog.Builder(this)
                .setTitle("Permissão de Localização")
                .setMessage("A permissão de localização foi negada. Para ver a sua posição no mapa, active-a nas Definições do telemóvel.\n\nO mapa do van vai abrir na mesma — só a sua localização não aparecerá.")
                .setPositiveButton("Abrir Definições") { _, _ ->
                    val intent = android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    intent.data = android.net.Uri.fromParts("package", packageName, null)
                    startActivity(intent)
                }
                .setNegativeButton("Continuar sem localização") { _, _ ->
                    inicializarMapa(savedInstanceState)
                }
                .setCancelable(false)
                .show()
            return
        } else if (!permGranted) {
            // Pedir permissão pela primeira vez
            ActivityCompat.requestPermissions(this,
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), LOCATION_PERMISSION_REQUEST_CODE)
        }

        inicializarMapa(savedInstanceState)
    }

    private fun inicializarMapa(savedInstanceState: Bundle?) {
        try {
            carro1 = criarCarro().apply { vehicleId = 11153984L }
        } catch (e: Exception) {
            Log.e("MapActivity", "Erro ao criar carro: ${e.message}")
        }

        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (!task.isSuccessful) Log.w("MapActivity", "Firebase token falhou", task.exception)
        }

        try {
            fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        } catch (e: Exception) {
            Log.w("MapActivity", "FusedLocation não disponível: ${e.message}")
        }

        try {
            mapView = findViewById(R.id.mapView)
            if (mapView != null) {
                mapView!!.onCreate(savedInstanceState)
                mapView!!.getMapAsync(this)
            } else {
                mostrarErro("MapView não encontrado no layout.")
                return
            }
        } catch (e: Exception) {
            mostrarErro("Erro ao iniciar o mapa: ${e.message}\n\nVerifica se o Google Play Services está actualizado.")
            return
        }

        try {
            val fabSendLocation = findViewById<FloatingActionButton>(R.id.fab_send_location)
            fabSendLocation?.setOnClickListener { sendCurrentLocationAndAddMarker() }
        } catch (e: Exception) {
            Log.w("MapActivity", "FAB não encontrado: ${e.message}")
        }
    }

    private fun mostrarErro(mensagem: String) {
        Log.e("MapActivity", "ERRO: $mensagem")
        android.app.AlertDialog.Builder(this)
            .setTitle("Erro ao abrir o Mapa")
            .setMessage(mensagem)
            .setPositiveButton("OK") { _, _ -> finish() }
            .setCancelable(false)
            .show()
    }

    override fun onMapReady(map: GoogleMap) {
        mMap = map
        mMap!!.mapType = GoogleMap.MAP_TYPE_NORMAL
        mMap!!.setMapStyle(null)


        val initialLocation = LatLng(latitude, longitude)
        mMap!!.moveCamera(CameraUpdateFactory.newLatLngZoom(initialLocation, 12f))
        startLocationUpdates()
    }

    private fun startLocationUpdates() {
        handler = Handler(Looper.getMainLooper())
        locationUpdater = object : Runnable {
            override fun run() {
                // Passamos o carro a ser atualizado
                carro1?.let { fetchCarLocations(it) }
                handler?.postDelayed(this, UPDATE_INTERVAL.toLong())
            }
        }
        handler?.post(locationUpdater!!)
    }

    // MÉTODO ATUALIZADO PARA RECEBER O CARRO E USAR SEUS DADOS DE ESTADO
    private fun fetchCarLocations(carro: Carro) {
        val currentPeriodKey = getCurrentPeriodKey()
        val lastCheckedPeriod = carro.getCurrentPeriodKey() // Usa o estado do carro

        // --- 1. LÓGICA DE LIMPEZA E INTERRUPÇÃO ---

        // Se o período MUDOU (ou se entramos/saímos de um período)
        val periodChanged = lastCheckedPeriod != currentPeriodKey

        if (periodChanged) {
            carro.setCurrentPeriodKey(currentPeriodKey) // Atualiza o novo período no carro

            // Se o NOVO período for NULL (saímos do horário de rota)
            if (currentPeriodKey == null) {
                Log.d("MapActivity", "SAÍDA DO PERÍODO DE ROTAS (${lastCheckedPeriod} -> NULL). LIMPEZA DO CARRO.")
                carro.resetEstadoRota() // Limpa o estado e o mapa visualmente
                mMap?.clear() // Limpeza total do mapa (se houver outros elementos não ligados ao carro)
                return // 🛑 Interrompe se estiver fora do horário.
            }

            // Se o período MUDOU (ex: MANHA -> TARDE), LIMPA TUDO.
            if (lastCheckedPeriod != null && currentPeriodKey != null) {
                Log.d("MapActivity", "MUDANÇA DE PERÍODO DETECTADA: ${lastCheckedPeriod} -> ${currentPeriodKey}. Limpando histórico do carro.")
                carro.resetEstadoRota() // Limpa o estado e o mapa visualmente
            }
        }

        // --- 2. VERIFICAÇÃO FINAL PARA BUSCA ---

        if (currentPeriodKey == null) {
            Log.e("MapActivity", "currentPeriodKey é nulo, busca interrompida.")
            return
        }

        // Inicia a busca...
        fetchAuthToken { token ->
            if (token == null) {
                Log.e("MapActivity", "Falha ao obter token, não é possível buscar localizações")
                return@fetchAuthToken
            }

            val service = RetrofitClient.getClient("https://api.getrak.com/v0.1/public/").create(CarLocationService::class.java)

            // ⚠️ CORREÇÃO DE TIPO: Converte Long para Int para a chamada da API (ou usa 'toInt()' se for seguro)
            val vehicleId = carro.getVehicleId()?.toInt() ?: return@fetchAuthToken

            // ⚠️ O getCurrentPeriod AGORA USA O lastFetchedTimestamp DO CARRO
            val period = getCurrentPeriod(carro.getLastFetchedTimestamp())

            if (period == null) {
                Log.e("MapActivity", "getCurrentPeriod retornou nulo de forma inesperada. Pulando busca.")
                return@fetchAuthToken
            }

            val (startDate, endDate) = period

            service.getCarLocations("Bearer $token", vehicleId, startDate, endDate)
                .enqueue(object : Callback<List<Coordenada>?> {
                    override fun onResponse(
                        call: Call<List<Coordenada>?>,
                        response: Response<List<Coordenada>?>
                    ) {
                        if (response.isSuccessful && response.body() != null) {
                            Log.d("MapActivity", "API OK (onResponse). Tamanho: ${response.body()?.size ?: 0}")
                            // Passa o carro e os dados
                            CoroutineScope(Dispatchers.Main).launch {
                                updateMarkers(carro, response.body())
                            }
                        } else {
                            Log.e("MapActivity", "Erro HTTP na resposta: " + response.code())
                            // Passa o carro e lista vazia
                            CoroutineScope(Dispatchers.Main).launch {
                                updateMarkers(carro, emptyList())
                            }
                        }
                    }

                    override fun onFailure(call: Call<List<Coordenada>?>, t: Throwable) {
                        Log.e("MapActivity", "Falha na chamada (onFailure): " + t.message)
                        // Passa o carro e lista vazia
                        CoroutineScope(Dispatchers.Main).launch {
                            updateMarkers(carro, emptyList())
                        }
                    }
                })
        }
    }

    // FUNÇÃO MODIFICADA: Recebe o Carro, Usa o Histórico e Atualiza o Estado do Carro
    private suspend fun updateMarkers(carro: Carro, coordenadasNovas: List<Coordenada>?) {
        if (mMap == null) return

        try {
            if (isInternetAvailable()) {

                if (!coordenadasNovas.isNullOrEmpty()) {
                    Log.d("MapActivity", "SUCESSO: Recebidas ${coordenadasNovas.size} coordenadas novas. Redesenhando rota COMPLETA.")

                    // 1. --- ATUALIZAÇÃO DO HISTÓRICO ---
                    carro.getHistoricoCoordenadas().addAll(coordenadasNovas)

                    // 2. --- LIMPEZA DE ELEMENTOS ANTIGOS ---
                    carro.getMarkerNoMapa()?.remove()
                    carro.getRotaNoMapa()?.remove()
                    carro.setMarkerNoMapa(null)
                    carro.setRotaNoMapa(null)
                    // ------------------------------------

                    // 3. OTIMIZAÇÃO: Atualiza o timestamp da última coordenada para a próxima busca
                    carro.setLastFetchedTimestamp(coordenadasNovas.last().data)

                    // 4. --- DESENHA USANDO O HISTÓRICO COMPLETO ---
                    adicionarMarcador(carro, carro.getHistoricoCoordenadas())

                    // 5. Verifica e adiciona marcadores de parada APENAS para os novos pontos
                    checkAndAddStopMarkers(carro, coordenadasNovas)

                } else {
                    // Se a lista estiver vazia, os elementos antigos do carro permanecem na tela (MarkerNoMapa e RotaNoMapa)
                    Log.d("MapActivity", "ALERTA: Nenhuma coordenada nova retornada. MAPA ANTERIOR MANTIDO.")
                }

            } else {
                Log.e("UpdateMarkers", "Sem conexão com a Internet. Mantendo última visualização.")
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Log.e("MapActivity", "Erro ao processar marcadores: ${e.message}")
        }
    }

    /**
     * Itera sobre as coordenadas e aplica duas regras de marcação, usando o estado do Carro.
     */
    private fun checkAndAddStopMarkers(carro: Carro, coordenadas: List<Coordenada>) {
        val periodoKey = carro.getCurrentPeriodKey() ?: return

        for (coord in coordenadas) {
            val latLng = LatLng(coord.lat, coord.lon)
            val date: Date = try {
                TIME_FORMAT_DATA.parse(coord.data) ?: continue
            } catch (e: Exception) {
                Log.e("MapActivity", "Erro ao parsear data: ${coord.data}", e)
                continue
            }

            val timestamp = date.time
            val calendar = Calendar.getInstance().apply { time = date }
            val minute = calendar.get(Calendar.MINUTE)

            // --- REGRA 1: MARCAÇÃO DE TEMPO AGENDADO (MÚLTIPLO DE 5 MINUTOS) ---

            val minutesKey = TIME_FORMAT_MINUTES.format(date)

            if (minute % 5 == 0) {
                // USA A HASHSET DO CARRO
                if (carro.getStopMarkers5Min().add(minutesKey)) {
                    val timeString = TIME_FORMAT_TIME.format(date)

                    // Marcador AGENDADO (VERMELHO)
                    val stopIconWithTime = createTimeMarkerIcon(timeString, Color.RED)

                    mMap?.addMarker(
                        MarkerOptions()
                            .position(latLng)
                            .title("Ponto Agendado ($periodoKey)")
                            .snippet("Horário: $timeString | Velocidade: ${coord.velocidade} km/h")
                            .icon(stopIconWithTime)
                    )
                    Log.d("MapActivity", "Marcou Ponto Agendado: $minutesKey")

                }
            }


            // --- REGRA 2: MARCAÇÃO DE PARADA POR VELOCIDADE ZERO ---

            if (coord.velocidade == 0) {
                // USA A HASHSET DO CARRO
                if (carro.getStopMarkersZeroSpeed().add(timestamp)) {
                    val timeString = TIME_FORMAT_TIME.format(date)

                    // Marcador de VELOCIDADE ZERO (VERDE)
                    val stopIconWithTime = createTimeMarkerIcon(timeString, Color.GREEN)

                    mMap?.addMarker(
                        MarkerOptions()
                            .position(latLng)
                            .title("Parada Detectada ($periodoKey)")
                            .snippet("Horário: $timeString | Velocidade: 0 km/h")
                            .icon(stopIconWithTime)
                    )
                    Log.d("MapActivity", "Marcou Parada Zero: ${coord.data}")
                }
            }
        }
    }

    /**
     * Cria e retorna um BitmapDescriptor customizado com o horário desenhado.
     */
    private fun createTimeMarkerIcon(timeString: String, textColor: Int): BitmapDescriptor {
        val drawable = ResourcesCompat.getDrawable(resources, R.drawable.ic_stop_point, null)

        if (drawable == null) {
            Log.e("MapActivity", "Recurso R.drawable.ic_stop_point não encontrado. Usando Fallback.")
            return BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)
        }

        val baseBitmap = (drawable as BitmapDrawable).bitmap
        val targetWidth = 100
        val targetHeight = 100

        val finalBitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(finalBitmap)

        val scaledBitmap = Bitmap.createScaledBitmap(baseBitmap, 50, 50, false)

        val iconLeft = (targetWidth - scaledBitmap.width) / 2f
        val iconTop = (targetHeight - scaledBitmap.height) / 2f
        canvas.drawBitmap(scaledBitmap, iconLeft, iconTop, null)

        val paint = Paint()
        paint.color = textColor
        paint.textSize = 18f
        paint.isFakeBoldText = true
        paint.textAlign = Paint.Align.CENTER

        val xPos = canvas.width / 2f
        val yPos = iconTop + scaledBitmap.height / 2f + 5f

        canvas.drawText(timeString, xPos, yPos, paint)

        return BitmapDescriptorFactory.fromBitmap(finalBitmap)
    }

    /**
     * Retorna a chave do período atual (MANHA, TARDE, NOITE).
     */
    private fun getCurrentPeriodKey(): String? {
        val currentTime = Calendar.getInstance()

        val morningStart = createCalendar(6, 0)
        val morningEnd = createCalendar(9, 0)

        val noonStart = createCalendar(10, 50)
        val noonEnd = createCalendar(14, 0)

        val afternoonStart = createCalendar(16, 20)
        val afternoonEnd = createCalendar(20, 0)

        return when {
            isBetween(currentTime, morningStart, morningEnd) -> "MANHA"
            isBetween(currentTime, noonStart, noonEnd) -> "TARDE"
            isBetween(currentTime, afternoonStart, afternoonEnd) -> "NOITE"
            else -> null
        }
    }

    /**
     * Determina o período atual e retorna as datas de início e fim no formato esperado,
     * usando o último timestamp buscado para otimização (incremental).
     */
    private fun getCurrentPeriod(lastTimestamp: String?): Pair<String, String>? {
        val currentTime = Calendar.getInstance()

        // Configurações de período
        val morningStart = createCalendar(6, 0)
        val morningEnd = createCalendar(9, 0)
        val noonStart = createCalendar(10, 50)
        val noonEnd = createCalendar(15, 0)
        val afternoonStart = createCalendar(16, 20)
        val afternoonEnd = createCalendar(20, 0)

        val currentDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(currentTime.time)
        val currentDateTime = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault()).format(currentTime.time)

        // 1. Define o horário de início padrão para o período
        val periodStartTime = when {
            isBetween(currentTime, morningStart, morningEnd) -> "${currentDate}T06:00:00"
            isBetween(currentTime, noonStart, noonEnd) -> "${currentDate}T10:50:00"
            isBetween(currentTime, afternoonStart, afternoonEnd) -> "${currentDate}T16:00:00"
            else -> return null // Fora de qualquer período
        }

        // 2. Determina o horário de início da busca OTIMIZADA:
        val searchStartDate = if (lastTimestamp != null) {
            try {
                val lastDate = TIME_FORMAT_DATA.parse(lastTimestamp)

                if (lastDate != null && TIME_FORMAT_DATA.parse(periodStartTime)?.before(lastDate) == true) {
                    val calendar = Calendar.getInstance().apply { time = lastDate }
                    // Começa 1 segundo após o último ponto para evitar duplicatas
                    calendar.add(Calendar.SECOND, 1)
                    TIME_FORMAT_DATA.format(calendar.time)
                } else {
                    periodStartTime
                }
            } catch (e: Exception) {
                periodStartTime
            }
        } else {
            periodStartTime
        }

        return Pair(searchStartDate, currentDateTime)
    }

    private fun isBetween(currentTime: Calendar, startTime: Calendar, endTime: Calendar): Boolean {
        return currentTime.after(startTime) && currentTime.before(endTime)
    }

    private fun createCalendar(hour: Int, minute: Int): Calendar {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    private fun redesenharMarcadoresHistoricos() {
        // NENHUMA AÇÃO É NECESSÁRIA.
    }


    // FUNÇÃO MODIFICADA: Recebe o histórico COMPLETO
    private fun adicionarMarcador(carro: Carro, coordenadasHistorico: List<Coordenada>?) {
        try {
            if (!coordenadasHistorico.isNullOrEmpty()) {
                val sortedCoordenadas = coordenadasHistorico.sortedBy { it.data }
                // Atualiza a lista antiga (localizacoes) para compatibilidade, se necessário
                carro.localizacoes = sortedCoordenadas
                carro.nomeNoMapa = "Hilton"

                val lastLocation = sortedCoordenadas.last()
                val latLng = LatLng(lastLocation.lat, lastLocation.lon)
                carro.latLng = latLng

                move(carro)
            }
            // DESENHA A ROTA USANDO O HISTÓRICO COMPLETO
            desenharRota(carro, coordenadasHistorico)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun move(carro: Carro) {
        try {
            // ARMAZENA O MARCADOR CRIADO NO CAMPO DO CARRO
            val novoMarker = mMap!!.addMarker(carro.marker)
            carro.setMarkerNoMapa(novoMarker)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun isInternetAvailable(): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val ipAddr = InetAddress.getByName("google.com")
                ipAddr.hostAddress?.isNotEmpty() == true
            } catch (e: Exception) {
                false
            }
        }
    }

    // FUNÇÃO MODIFICADA: Recebe o carro e armazena a referência da polilinha nele
    private fun desenharRota(carro: Carro, listLocations: List<Coordenada>?) {
        if (mMap == null || listLocations.isNullOrEmpty()) return

        val options = PolylineOptions()
            .color(Color.parseColor("#CC0000FF"))
            .width(5f)
            .visible(true)

        for (locRecorded in listLocations) {
            options.add(LatLng(locRecorded.lat, locRecorded.lon))
        }

        // ARMAZENA A POLILINHA CRIADA NO CAMPO DO CARRO
        val novaPolyline = mMap!!.addPolyline(options)
        carro.setRotaNoMapa(novaPolyline)
    }

    // ⚠️ CORREÇÃO DE PERMISSÃO: Adicionado checkPermission explícito
    private fun getCurrentLocation(callback: (LatLng?) -> Unit) {
        // Se a permissão não foi concedida (seja Fine ou Coarse)
        if (!isLocationPermissionGranted(this)) {
            Log.e("MapActivity", "Tentativa de obter localização sem permissão.")
            callback(null)
            return
        }

        // ⚠️ CORREÇÃO: Chama o método APENAS se a permissão for concedida.
        // O checkPermission é feito acima pelo isLocationPermissionGranted
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED || ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            fusedLocationClient.lastLocation
                .addOnSuccessListener(this) { location ->
                    if (location != null) {
                        callback(LatLng(location.latitude, location.longitude))
                    } else {
                        Log.e("MapActivity", "Localização não disponível.")
                        callback(null)
                    }
                }
        } else {
            // Isso só deve acontecer se a permissão for revogada entre a chamada.
            Log.e("MapActivity", "Permissão negada no último check de segurança.")
            callback(null)
        }
    }

    private fun sendCurrentLocationAndAddMarker() {
        if (mMap != null) {
            getCurrentLocation { latLng ->
                latLng?.let {
                    val message = "Você está aqui !!"
                    Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                    Log.d("MapActivity", message)

                    val markerOptions = MarkerOptions()
                        .position(it)
                        .title("Sua Localização")
                        .snippet("Lat: ${it.latitude}, Lng: ${it.longitude}")
                        .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
                    val userMarker = mMap!!.addMarker(markerOptions)

                    mMap!!.animateCamera(CameraUpdateFactory.newLatLngZoom(it, 15f))

                    userMarker?.let { marker ->
                        vehicleMarkers["user_location"] = marker
                    }

                    addGeofencesWithPermissionCheck(this, it)

                    FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                        if (!task.isSuccessful) {
                            Log.w("MapActivity", "Falha ao obter o token do dispositivo.", task.exception)
                            return@addOnCompleteListener
                        }

                        val deviceToken = task.result
                        Log.d("MapActivity", "Token do dispositivo: $deviceToken")

                        sendTokenToServer(deviceToken,it)
                    }

                } ?: run {
                    // Este bloco é executado se getCurrentLocation retornar null (permissão negada ou localização indisponível)
                    Log.d("MapActivity", "Localização é nula, não adicionando marcador.")
                }
            }
        } else {
            Toast.makeText(this, "Mapa não está pronto", Toast.LENGTH_SHORT).show()
        }
    }

    private fun sendTokenToServer(token: String?, latLan : LatLng) {
        if (token != null) {
            val service = RetrofitClient.getClient(Util.getEndPoint()).create(LoginService::class.java)

            AppSingleton.loggedUser.tokenFCM = token;
            AppSingleton.loggedUser.latitude = latLan.latitude;
            AppSingleton.loggedUser.longitude = latLan.longitude;

            service.sendDeviceToken(AppSingleton.loggedUser).enqueue(object : Callback<Void> {
                override fun onResponse(call: Call<Void>, response: Response<Void>) {
                    if (response.isSuccessful) {
                        Log.d("MapActivity", "Token enviado com sucesso!")
                    } else {
                        Log.e("MapActivity", "Erro ao enviar o token: ${response.code()}")
                    }
                }

                override fun onFailure(call: Call<Void>, t: Throwable) {
                    Log.e("MapActivity", "Falha na chamada para enviar token: ${t.message}")
                }
            })
        } else {
            Log.e("MapActivity", "Token do dispositivo está nulo.")
        }
    }


    fun addGeofencesWithPermissionCheck(context: Context, latLng: LatLng) {
        if (isLocationPermissionGranted(context)) {
            GeofenceService.addGeofences(context, latLng.latitude, latLng.longitude)
        } else {
            // Se a permissão não foi concedida aqui, solicitamos novamente
            requestLocationPermission(this)
        }
    }

    fun isLocationPermissionGranted(context: Context): Boolean {
        // Verifica se a permissão FINE (mais precisa) foi concedida
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * FUNÇÃO AJUSTADA: Solicita ACCESS_FINE_LOCATION e ACCESS_BACKGROUND_LOCATION (para Q+).
     */
    private fun requestLocationPermission(activity: Activity?) {
        if (activity == null) return

        // Apenas localização em primeiro plano (ACCESS_FINE_LOCATION)
        // NÃO pedir ACCESS_BACKGROUND_LOCATION — abre as Definições do Android e tira o utilizador do app
        val permissionsToRequest = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION)

        val fineGranted = isLocationPermissionGranted(activity)
        if (fineGranted) {
            return
        }

        if (ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        ) {
            // Mostrar uma explicação para o usuário (melhorar UX)
        } else {
            // Solicita as permissões
            ActivityCompat.requestPermissions(
                activity,
                permissionsToRequest.toTypedArray(),
                LOCATION_PERMISSION_REQUEST_CODE
            )
        }
    }

    /**
     * FUNÇÃO TRATADORA: Trata o resultado da solicitação de permissão.
     */
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                // Permissão concedida — inicializar mapa se ainda não foi
                Log.d("MapActivity", "Permissão concedida")
                if (mapView == null) inicializarMapa(null)
            } else {
                // Negada — mapa abre na mesma mas sem localização do utilizador
                Toast.makeText(this, "O mapa do van vai funcionar, mas a sua localização não será mostrada.", Toast.LENGTH_LONG).show()
                if (mapView == null) inicializarMapa(null)
            }
        }
    }


    override fun onResume() {
        super.onResume()
        mapView?.onResume()
        locationUpdater?.let { handler?.post(it) }
    }

    override fun onPause() {
        super.onPause()
        mapView?.onPause()
        locationUpdater?.let { handler?.removeCallbacks(it) }
    }

    override fun onDestroy() {
        super.onDestroy()
        mapView?.onDestroy()
        locationUpdater?.let { handler?.removeCallbacks(it) }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        mapView?.onLowMemory()
    }

    companion object {
        private const val UPDATE_INTERVAL = 5000 // 5 segundos
    }

    private fun criarCarro(): Carro {
        val carro = Carro()
        val mrko = MarkerOptions()
        mrko.title(carro.nomeNoMapa)
        carro.isAtivo = true
        val drawable = ResourcesCompat.getDrawable(resources, R.drawable.onibus1, null)
        val b1 = (drawable as BitmapDrawable).bitmap
        val smallMarker1 = Bitmap.createScaledBitmap(b1, 125, 52, false)
        mrko.icon(BitmapDescriptorFactory.fromBitmap(smallMarker1))
        carro.marker = mrko
        return carro
    }

    private fun fetchAuthToken(callback: (String?) -> Unit) {
        val retrofit = Retrofit.Builder()
            .baseUrl("https://api.getrak.com/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        val authService = retrofit.create(AuthService::class.java)

        val grantType = "password"
        val username = "tefamel.abimael@federaltracker"
        val password = "10203040"
        val authorization = "Basic ZmVkZXJhbHRyYWNrZXI6OGRSVmpVMU9lcnVP"

        val headers = mapOf("Authorization" to authorization, "Content-Type" to "application/x-www-form-urlencoded")

        authService.getAuthToken(headers, grantType, username, password)
            .enqueue(object : Callback<AuthResponse> {
                override fun onResponse(call: Call<AuthResponse>, response: Response<AuthResponse>) {
                    if (response.isSuccessful) {
                        callback(response.body()?.accessToken)
                    } else {
                        Log.e("AuthService", "Falha na resposta: ${response.code()}")
                        callback(null)
                    }
                }

                override fun onFailure(call: Call<AuthResponse>, t: Throwable) {
                    Log.e("AuthService", "Falha na chamada: ${t.message}")
                    callback(null)
                }
            })
    }
}