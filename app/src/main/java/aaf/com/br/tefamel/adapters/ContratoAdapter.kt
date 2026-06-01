package aaf.com.br.tefamel.adapters

import aaf.com.br.tefamel.beta.databinding.ItemContratoBinding
import aaf.com.br.tefamel.activities.FinanceiroActivity
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.aaf.escolar.ContratoAlunoDTO
import java.text.SimpleDateFormat
import java.util.Locale

class ContratoAdapter(
    private val context: Context,
    private val contratos: List<ContratoAlunoDTO>
) : RecyclerView.Adapter<ContratoAdapter.ContratoViewHolder>() {

    // controla posições expandidas
    private val expandedPositions = mutableSetOf<Int>()

    inner class ContratoViewHolder(val binding: ItemContratoBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ContratoViewHolder {
        val binding = ItemContratoBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ContratoViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ContratoViewHolder, position: Int) {
        val contrato = contratos[position]
        val sdf = SimpleDateFormat("EEEE dd/MM/yyyy", Locale("pt","BR"))

        with(holder.binding) {
            // Ordena boletos do mais antigo para o mais novo
            contrato.boletos.sortBy { it.vencimento }

            // Calcula valor total do contrato somando os boletos
            val totalBoletos = contrato.boletos.sumOf { it.valorNominal ?: 0.0 }
            tvValorContrato.text = "R$ %.2f".format(totalBoletos)

            tvAnoContrato.text = "Contrato ${contrato.ano}"
            tvDataCriacao.text = "Criado em: ${sdf.format(contrato.dataCriacao)}"
            tvResponsavel.text = "Responsável: ${contrato.nomeResponsavel}"

            // Configura RecyclerView de boletos
            rvBoletos.layoutManager = LinearLayoutManager(context)
            rvBoletos.adapter = BoletoAdapter(context as FinanceiroActivity, contrato.boletos)

            // Visibilidade expandida
            llBoletosContainer.visibility = if (expandedPositions.contains(position)) {
                View.VISIBLE
            } else {
                View.GONE
            }

            // NOVO: AÇÕES DE DOWNLOAD E COMPARTILHAMENTO DO CONTRATO
            val financeiroActivity = context as FinanceiroActivity

            actionContratoDownload.setOnClickListener {
                financeiroActivity.processarContratoPDF(contrato.idContrato, false)
            }
            actionContratoCompartilhar.setOnClickListener {
                financeiroActivity.processarContratoPDF(contrato.idContrato, true)
            }
            actionIRDownload.setOnClickListener {
                financeiroActivity.processarDeclaracaoIR(contrato.idContrato, false)
            }
            actionIRCompartilhar.setOnClickListener {
                financeiroActivity.processarDeclaracaoIR(contrato.idContrato, true)
            }


            // CLIQUE NO ITEM PAI PARA EXPANDIR/COLAPSAR
            root.setOnClickListener {
                if (llBoletosContainer.visibility == View.VISIBLE) {
                    llBoletosContainer.visibility = View.GONE
                    expandedPositions.remove(position)
                } else {
                    llBoletosContainer.visibility = View.VISIBLE
                    expandedPositions.add(position)
                }
            }
        }
    }


    override fun getItemCount(): Int = contratos.size
}