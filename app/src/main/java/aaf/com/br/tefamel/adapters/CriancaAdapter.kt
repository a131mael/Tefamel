package aaf.com.br.tefamel.adapters

import aaf.com.br.tefamel.beta.R
import aaf.com.br.tefamel.utils.AppSingleton
import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Filter
import android.widget.Filterable
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import org.aaf.escolar.AlunoDTO
import java.util.Locale

class CriancaAdapter(
    private val listaOriginal: List<AlunoDTO>,
    private val listener: OnCriancaClickListener
) : RecyclerView.Adapter<CriancaAdapter.CriancaViewHolder>(), Filterable {

    private val listaFiltrada: MutableList<AlunoDTO> = ArrayList(listaOriginal)

    // Mostra botões de contacto só para motorista (1) e monitor (9)
    private val isFuncionario: Boolean
        get() = AppSingleton.loggedUser?.tipoMembro == 1 ||
                AppSingleton.loggedUser?.tipoMembro == 9

    interface OnCriancaClickListener {
        fun onCriancaClick(aluno: AlunoDTO?)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CriancaViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_crianca, parent, false)
        return CriancaViewHolder(view)
    }

    override fun onBindViewHolder(holder: CriancaViewHolder, position: Int) {
        val aluno = listaFiltrada[position]
        holder.tvNome.text    = aluno.nomeAluno ?: ""
        holder.tvEscola.text  = aluno.escola?.toString() ?: "Escola não informada"
        holder.tvPeriodo.text = aluno.periodo ?: ""

        // Toque no cartão → abre detalhe
        holder.itemView.setOnClickListener { listener.onCriancaClick(aluno) }

        // Botões de contacto rápido
        if (isFuncionario && !aluno.contatoTelefone1.isNullOrBlank()) {
            holder.layoutBotoes.visibility = View.VISIBLE

            val telefone = aluno.contatoTelefone1
                .replace(Regex("[^0-9]"), "")
                .let { if (it.length == 11) "55$it" else it }

            holder.btnLigar.setOnClickListener {
                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$telefone"))
                it.context.startActivity(intent)
            }

            holder.btnWhatsApp.setOnClickListener {
                val url = "https://wa.me/$telefone"
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                it.context.startActivity(intent)
            }
        } else {
            holder.layoutBotoes.visibility = View.GONE
        }
    }

    override fun getItemCount(): Int = listaFiltrada.size

    override fun getFilter(): Filter {
        return object : Filter() {
            override fun performFiltering(constraint: CharSequence): FilterResults {
                val query = constraint.toString().lowercase(Locale.getDefault()).trim()
                val resultado: MutableList<AlunoDTO> = if (query.isEmpty()) {
                    ArrayList(listaOriginal)
                } else {
                    listaOriginal.filter { aluno ->
                        aluno.nomeAluno?.lowercase(Locale.getDefault())?.contains(query) == true ||
                        aluno.escola?.toString()?.lowercase(Locale.getDefault())?.contains(query) == true ||
                        aluno.periodo?.lowercase(Locale.getDefault())?.contains(query) == true ||
                        aluno.serie?.lowercase(Locale.getDefault())?.contains(query) == true ||
                        aluno.enderecoAluno?.lowercase(Locale.getDefault())?.contains(query) == true
                    }.toMutableList()
                }
                return FilterResults().also { it.values = resultado }
            }

            override fun publishResults(constraint: CharSequence, results: FilterResults) {
                listaFiltrada.clear()
                @Suppress("UNCHECKED_CAST")
                listaFiltrada.addAll(results.values as List<AlunoDTO>)
                notifyDataSetChanged()
            }
        }
    }

    class CriancaViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvNome: TextView         = itemView.findViewById(R.id.txtNomeCrianca)
        val tvEscola: TextView       = itemView.findViewById(R.id.txtEscolaCrianca)
        val tvPeriodo: TextView      = itemView.findViewById(R.id.txtPeriodoCrianca)
        val layoutBotoes: LinearLayout = itemView.findViewById(R.id.layoutBotoesContato)
        val btnLigar: ImageButton    = itemView.findViewById(R.id.btnLigar)
        val btnWhatsApp: ImageButton = itemView.findViewById(R.id.btnWhatsApp)
    }
}
