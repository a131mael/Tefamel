package aaf.com.br.tefamel.adapters

import aaf.com.br.tefamel.beta.R
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Filter
import android.widget.Filterable
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import org.aaf.escolar.AlunoDTO
import java.util.Locale

class CriancaAdapter(
    private val listaOriginal: List<AlunoDTO>,
    private val listener: OnCriancaClickListener
) : RecyclerView.Adapter<CriancaAdapter.CriancaViewHolder>(), Filterable {

    private val listaFiltrada: MutableList<AlunoDTO> = ArrayList(listaOriginal)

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
        holder.itemView.setOnClickListener { listener.onCriancaClick(aluno) }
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
        val tvNome: TextView    = itemView.findViewById(R.id.txtNomeCrianca)
        val tvEscola: TextView  = itemView.findViewById(R.id.txtEscolaCrianca)
        val tvPeriodo: TextView = itemView.findViewById(R.id.txtPeriodoCrianca)
    }
}
