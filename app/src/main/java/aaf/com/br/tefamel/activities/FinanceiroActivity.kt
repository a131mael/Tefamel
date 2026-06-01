package aaf.com.br.tefamel.activities

import aaf.com.br.tefamel.adapters.ContratoAdapter
import aaf.com.br.tefamel.beta.R
import aaf.com.br.tefamel.beta.databinding.ActivityFinanceiroBinding
import aaf.com.br.tefamel.network.ContratoService
import aaf.com.br.tefamel.network.Util
import aaf.com.br.tefamel.utils.* // Importação necessária para AppSingleton, Deserializers, PDFUtils, PDFManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.gson.GsonBuilder
import com.google.gson.JsonElement
import com.google.gson.reflect.TypeToken
import org.aaf.escolar.ContratoAlunoDTO
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date

class FinanceiroActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFinanceiroBinding

    private val gson = GsonBuilder()
        .registerTypeAdapter(ContratoAlunoDTO::class.java, ContratoAlunoDeserializer())
        .registerTypeAdapter(Date::class.java, DateDeserializer())
        .create()

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(Util.getEndPoint())
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    // Serviço de Contratos/Boletos
    private val service: ContratoService by lazy {
        retrofit.create(ContratoService::class.java)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFinanceiroBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.rvContratos.layoutManager = LinearLayoutManager(this)
        carregarContratos()

        binding.bottomNavigationView.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.navigation_localizacao -> {
                    startActivity(Intent(this, MapActivity::class.java))
                    true
                }
                R.id.navigation_financeiro -> true
                R.id.navigation_recados -> {
                    startActivity(Intent(this, ConfiguracoesActivity::class.java))
                    true
                }
                else -> false
            }
        }

        binding.fabFaleFinanceiro.setOnClickListener {
            abrirWhatsAppFinanceiro()
        }
    }

    private fun showLoading(isLoading: Boolean) {
        binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
    }

    private fun abrirWhatsAppFinanceiro() {
        val phoneNumber = "+554830930042"
        val message = "Olá, gostaria de falar com o financeiro."
        val url = "https://wa.me/${phoneNumber.replace("+", "")}?text=${Uri.encode(message)}"

        try {
            val intent = Intent(Intent.ACTION_VIEW)
            intent.data = Uri.parse(url)
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            val intent = Intent(Intent.ACTION_VIEW)
            intent.data = Uri.parse(url)
            startActivity(intent)
        }
    }

    private fun carregarContratos() {
        val user = AppSingleton.loggedUser ?: return

        // Coleta todos os filhos cadastrados (até 5)
        val ids = listOfNotNull(
            user.idCrianca1?.toLongOrNull(),
            user.idCrianca2?.toLongOrNull(),
            user.idCrianca3?.toLongOrNull(),
            user.idCrianca4?.toLongOrNull(),
            user.idCrianca5?.toLongOrNull()
        )
        if (ids.isEmpty()) return

        val todosContratos = mutableListOf<ContratoAlunoDTO>()
        var respostasPendentes = ids.size
        showLoading(true)

        ids.forEach { idAluno ->
            service.getContratosAluno(idAluno).enqueue(object : Callback<JsonElement> {
                override fun onResponse(call: Call<JsonElement>, response: Response<JsonElement>) {
                    try {
                        if (response.isSuccessful && response.body() != null) {
                            val body = response.body()!!
                            val itemsElement = when {
                                body.isJsonObject && body.asJsonObject.has("@items") -> body.asJsonObject.get("@items")
                                body.isJsonArray -> body.asJsonArray
                                else -> null
                            }
                            val contratos: List<ContratoAlunoDTO> = if (itemsElement != null && itemsElement.isJsonArray) {
                                val listType = object : TypeToken<List<ContratoAlunoDTO>>() {}.type
                                gson.fromJson(itemsElement, listType)
                            } else {
                                try {
                                    val listType = object : TypeToken<List<ContratoAlunoDTO>>() {}.type
                                    gson.fromJson(body, listType) ?: emptyList()
                                } catch (e: Exception) { emptyList() }
                            }
                            synchronized(todosContratos) { todosContratos.addAll(contratos) }
                        }
                    } catch (ex: Exception) { ex.printStackTrace() }

                    synchronized(this) {
                        respostasPendentes--
                        if (respostasPendentes == 0) {
                            runOnUiThread {
                                showLoading(false)
                                AppSingleton.contratos = todosContratos
                                if (todosContratos.isEmpty()) {
                                    Toast.makeText(this@FinanceiroActivity, "Nenhum contrato encontrado.", Toast.LENGTH_SHORT).show()
                                } else {
                                    // Ordenar por ano descendente (mais recente primeiro)
                                    todosContratos.sortByDescending { it.ano }
                                    binding.rvContratos.adapter = ContratoAdapter(this@FinanceiroActivity, todosContratos)
                                }
                            }
                        }
                    }
                }

                override fun onFailure(call: Call<JsonElement>, t: Throwable) {
                    synchronized(this) {
                        respostasPendentes--
                        if (respostasPendentes == 0) {
                            runOnUiThread {
                                showLoading(false)
                                Toast.makeText(this@FinanceiroActivity, "Erro ao carregar contratos.", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            })
        }
    }

    // -------------------------------------------------------------------------
    // Funções de Processamento de PDF (Download e Compartilhamento) - BOLETO
    // -------------------------------------------------------------------------

    fun processarBoletoPDF(idBoleto: Long, forSharing: Boolean) {
        val acao = if (forSharing) "Compartilhando" else "Baixando"
        Toast.makeText(this, "$acao boleto...", Toast.LENGTH_SHORT).show()
        showLoading(true)

        service.getBoletoPDF(idBoleto).enqueue(object : Callback<okhttp3.ResponseBody> {
            override fun onResponse(call: Call<okhttp3.ResponseBody>, response: Response<okhttp3.ResponseBody>) {
                showLoading(false)
                if (response.isSuccessful && response.body() != null) {
                    try {
                        val pdfBytes = response.body()!!.bytes()
                        if (pdfBytes == null || pdfBytes.isEmpty()) {
                            Toast.makeText(this@FinanceiroActivity, "Boleto sem conteúdo PDF.", Toast.LENGTH_LONG).show()
                            return
                        }
                        val dir = cacheDir ?: filesDir  // cacheDir é sempre disponível
                        dir.mkdirs()
                        val pdfFile = File(dir, "boleto_${idBoleto}.pdf")
                        FileOutputStream(pdfFile).use { it.write(pdfBytes) }
                        if (forSharing) compartilharPDFSeguro(pdfFile) else abrirPDFSeguro(pdfFile)
                    } catch (e: Exception) {
                        Toast.makeText(this@FinanceiroActivity, "Erro ao abrir boleto: ${e.javaClass.simpleName} — ${e.message ?: "erro desconhecido"}", Toast.LENGTH_LONG).show()
                    }
                } else {
                    Toast.makeText(this@FinanceiroActivity, "Boleto não disponível (código ${response.code()}).", Toast.LENGTH_LONG).show()
                }
            }
            override fun onFailure(call: Call<okhttp3.ResponseBody>, t: Throwable) {
                showLoading(false)
                Toast.makeText(this@FinanceiroActivity, "Sem conexão ao baixar boleto: ${t.message}", Toast.LENGTH_LONG).show()
            }
        })
    }

    // -------------------------------------------------------------------------
    // Funções de Processamento de PDF (Download e Compartilhamento) - CONTRATO
    // -------------------------------------------------------------------------

    fun processarContratoPDF(idContrato: Long, forSharing: Boolean) {
        val acao = if (forSharing) "Compartilhando" else "Baixando"
        Toast.makeText(this, "$acao contrato...", Toast.LENGTH_SHORT).show()
        showLoading(true)

        service.getContratoPDF(idContrato).enqueue(object : Callback<okhttp3.ResponseBody> {
            override fun onResponse(call: Call<okhttp3.ResponseBody>, response: Response<okhttp3.ResponseBody>) {
                showLoading(false)
                if (response.isSuccessful && response.body() != null) {
                    try {
                        val pdfBytes = response.body()!!.bytes()
                        if (pdfBytes == null || pdfBytes.isEmpty()) {
                            Toast.makeText(this@FinanceiroActivity, "Contrato sem conteúdo PDF.", Toast.LENGTH_LONG).show()
                            return
                        }
                        val dir = cacheDir ?: filesDir
                        dir.mkdirs()
                        val pdfFile = File(dir, "contrato_${idContrato}.pdf")
                        FileOutputStream(pdfFile).use { it.write(pdfBytes) }
                        if (forSharing) compartilharPDFSeguro(pdfFile) else abrirPDFSeguro(pdfFile)
                    } catch (e: Exception) {
                        Toast.makeText(this@FinanceiroActivity, "Erro: ${e.javaClass.simpleName} — ${e.message ?: "erro desconhecido"}", Toast.LENGTH_LONG).show()
                    }
                } else {
                    Toast.makeText(this@FinanceiroActivity, "Contrato não disponível (código ${response.code()}).", Toast.LENGTH_LONG).show()
                }
            }
            override fun onFailure(call: Call<okhttp3.ResponseBody>, t: Throwable) {
                showLoading(false)
                Toast.makeText(this@FinanceiroActivity, "Sem conexão: ${t.message}", Toast.LENGTH_LONG).show()
            }
        })
    }

    fun processarDeclaracaoIR(idContrato: Long, forSharing: Boolean) {
        val acao = if (forSharing) "Compartilhando" else "Baixando"
        Toast.makeText(this, "$acao declaração IR...", Toast.LENGTH_SHORT).show()
        showLoading(true)

        service.getPDFDeclaracaoIR(idContrato).enqueue(object : Callback<okhttp3.ResponseBody> {
            override fun onResponse(call: Call<okhttp3.ResponseBody>, response: Response<okhttp3.ResponseBody>) {
                showLoading(false)
                if (response.isSuccessful && response.body() != null) {
                    try {
                        val pdfBytes = response.body()!!.bytes()
                        if (pdfBytes == null || pdfBytes.isEmpty()) {
                            Toast.makeText(this@FinanceiroActivity, "Declaração IR sem conteúdo.", Toast.LENGTH_LONG).show()
                            return
                        }
                        val dir = cacheDir ?: filesDir
                        dir.mkdirs()
                        val pdfFile = File(dir, "declaracao_ir_${idContrato}.pdf")
                        FileOutputStream(pdfFile).use { it.write(pdfBytes) }
                        if (forSharing) compartilharPDFSeguro(pdfFile) else abrirPDFSeguro(pdfFile)
                    } catch (e: Exception) {
                        Toast.makeText(this@FinanceiroActivity, "Erro: ${e.javaClass.simpleName} — ${e.message ?: "erro desconhecido"}", Toast.LENGTH_LONG).show()
                    }
                } else {
                    Toast.makeText(this@FinanceiroActivity, "Declaração IR não disponível (código ${response.code()}).", Toast.LENGTH_LONG).show()
                }
            }
            override fun onFailure(call: Call<okhttp3.ResponseBody>, t: Throwable) {
                showLoading(false)
                Toast.makeText(this@FinanceiroActivity, "Sem conexão: ${t.message}", Toast.LENGTH_LONG).show()
            }
        })
    }


    /**
     * Abre um arquivo local usando FileProvider (usado para Baixar/Abrir).
     */
    private fun abrirPDFSeguro(file: File) {
        try {
            val fileUri: Uri = FileProvider.getUriForFile(
                this,
                "${applicationContext.packageName}.fileprovider", // ATENÇÃO: Verifique se este ID está correto no seu Manifest.
                file
            )

            val intent = Intent(Intent.ACTION_VIEW)
            intent.setDataAndType(fileUri, "application/pdf")
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

            startActivity(Intent.createChooser(intent, "Abrir Documento com"))

        } catch (e: Exception) {
            Toast.makeText(this, "Não foi possível abrir o arquivo PDF. ${e.message}", Toast.LENGTH_LONG).show()
            e.printStackTrace()
        }
    }

    /**
     * Compartilha um arquivo local usando FileProvider (usado para Compartilhar).
     */
    private fun compartilharPDFSeguro(file: File) {
        try {
            val fileUri: Uri = FileProvider.getUriForFile(
                this,
                "${applicationContext.packageName}.fileprovider", // ATENÇÃO: Verifique se este ID está correto no seu Manifest.
                file
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, fileUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(shareIntent, "Compartilhar Documento via"))

        } catch (e: Exception) {
            Toast.makeText(this, "Não foi possível compartilhar o arquivo PDF.", Toast.LENGTH_LONG).show()
            e.printStackTrace()
        }
    }

    // -------------------------------------------------------------------------
    // Funções Auxiliares (Pagar)
    // -------------------------------------------------------------------------

    /**
     * NOVO: Função para a ação 'PAGAR'. Copia a linha digitável e exibe mensagem de orientação.
     */
    fun copiarParaClipboard(linhaDigitavel: String) {
        if (linhaDigitavel.isBlank()) {
            Toast.makeText(this, "Linha digitável não disponível.", Toast.LENGTH_SHORT).show()
            return
        }

        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Código de Barras do Boleto", linhaDigitavel)
        clipboard.setPrimaryClip(clip)

        // NOVO: Mensagem de orientação clara
        Toast.makeText(
            this,
            "✅ Código de barras copiado! Agora, abra o app do seu banco e cole o código para pagar.",
            Toast.LENGTH_LONG
        ).show()
    }
}