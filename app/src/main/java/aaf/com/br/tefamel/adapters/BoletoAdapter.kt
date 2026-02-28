package aaf.com.br.tefamel.adapters

import aaf.com.br.tefamel.beta.databinding.ItemBoletoBinding
import aaf.com.br.tefamel.activities.FinanceiroActivity
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import android.graphics.Color
import android.view.View
import org.aaf.escolar.BoletoDTO
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Date
import android.widget.TextView
import androidx.core.content.ContextCompat
import aaf.com.br.tefamel.beta.R

// FUNÇÃO DE EXTENSÃO NECESSÁRIA PARA A COR DO STATUS
// CORES SUTIS
private const val COLOR_GREEN_PAGO = "#E8F5E9" // Verde muito claro
private const val COLOR_RED_ATRASADO = "#FFEBEE" // Vermelho muito claro
private const val COLOR_PADRAO = "#FFFFFF" // Branco

/**
 * Aplica uma cor de fundo na View dependendo do status do boleto e da data de vencimento.
 */
fun View.applyBoletoStatusColor(status: String?, vencimento: Date?) {
    // 1. VERIFICAÇÃO DE NULO
    if (status.isNullOrEmpty()) {
        this.setBackgroundColor(Color.parseColor(COLOR_PADRAO))
        return
    }

    val normalizedStatus = status.uppercase(Locale.ROOT).trim()
    val hoje = Date()

    when {
        // 🟢 PAGO: Se o status explicitamente contiver "PAGO" (prioridade máxima)
        normalizedStatus.contains("PAGO") -> {
            this.setBackgroundColor(Color.parseColor(COLOR_GREEN_PAGO))
        }

        // 🔴 ATRAZADO/VENCIDO: Se não está pago E a data de vencimento já passou
        vencimento != null && vencimento.before(hoje) -> {
            this.setBackgroundColor(Color.parseColor(COLOR_RED_ATRASADO))
        }

        // ⚪ A VENCER/OUTRO: Padrão
        else -> {
            this.setBackgroundColor(Color.parseColor(COLOR_PADRAO))
        }
    }
}
// -----------------------------------------------------------------------------

class BoletoAdapter(
    private val activity: FinanceiroActivity,
    private val boletos: List<BoletoDTO>
) : RecyclerView.Adapter<BoletoAdapter.BoletoViewHolder>() {

    inner class BoletoViewHolder(val binding: ItemBoletoBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BoletoViewHolder {
        val binding = ItemBoletoBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return BoletoViewHolder(binding)
    }

    override fun onBindViewHolder(holder: BoletoViewHolder, position: Int) {
        val boleto = boletos[position]

        // 1. DETERMINA O STATUS
        val status = boleto.statusBoleto
        val vencido = boleto.vencimento.before(Date())
        // Variável chave para a lógica de pagamento/desabilitação
        val estaPago = boleto.valorPago != null || (status != null && status.uppercase(Locale.ROOT).contains("PAGO"))

        val statusDisplay: String

        when {
            estaPago -> {
                statusDisplay = "PAGO"
            }
            vencido -> {
                statusDisplay = "ATRASADO"
            }
            else -> {
                statusDisplay = "A VENCER"
            }
        }


        with(holder.binding) {

            // 2. EXIBIÇÃO DO STATUS E COR
            tvBoletoStatus.text = statusDisplay

            root.findViewById<View>(R.id.boleto_item_container)?.applyBoletoStatusColor(statusDisplay, boleto.vencimento)

            // 3. DADOS PRINCIPAIS
            tvBoletoDescricao.text = "Boleto #${boleto.id}"
            tvBoletoValor.text = "Valor: R$ %.2f".format(boleto.valorNominal)
            val sdf = SimpleDateFormat("EEEE dd/MM/yyyy", Locale("pt","BR"))
            tvBoletoVencimento.text = "Vencimento: ${sdf.format(boleto.vencimento)}"

            // 4. AÇÕES DO BOLETO

            actionBoletoDownload.setOnClickListener {
                activity.processarBoletoPDF(boleto.id, false)
            }

            actionBoletoCompartilhar.setOnClickListener {
                activity.processarBoletoPDF(boleto.id, true)
            }

            // -----------------------------------------------------------------
            // TRATAMENTO DA AÇÃO PAGAR (Desabilitar/Mudar Texto)
            // -----------------------------------------------------------------

            val pagarContainer = actionBoletoPagar
            val pagarIcon = pagarContainer.getChildAt(0) as View
            val pagarText = pagarContainer.getChildAt(1) as TextView

            if (estaPago) {
                // Estado: PAGO
                pagarContainer.alpha = 0.4f
                pagarContainer.isClickable = false
                pagarContainer.setOnClickListener(null)

                // CORRIGIDO: Texto para indicar que já está pago
                pagarText.text = "Pagar"
                pagarIcon.alpha = 0.4f

            } else {
                // Estado: A Pagar (A VENCER ou ATRASADO)
                pagarContainer.alpha = 1.0f
                pagarContainer.isClickable = true

                // CORRIGIDO: Texto para indicar a AÇÃO a ser tomada
                pagarText.text = "Pagar"
                pagarIcon.alpha = 1.0f

                pagarContainer.setOnClickListener {
                    boleto.linhaDigitavel?.let { linha ->
                        activity.copiarParaClipboard(linha)
                    }
                }
            }
            // -----------------------------------------------------------------
        }
    }
    override fun getItemCount(): Int = boletos.size
}