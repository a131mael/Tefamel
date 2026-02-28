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

class CriancaAdapter(// Lista que vem da API
    private val listaOriginal: List<AlunoDTO>, private val listener: OnCriancaClickListener
) :
    RecyclerView.Adapter<CriancaAdapter.CriancaViewHolder>(), Filterable {
    private val listaFiltrada // Lista que muda conforme a busca
            : MutableList<AlunoDTO>

    // Interface para detectar o clique na criança e abrir os detalhes
    interface OnCriancaClickListener {
        fun onCriancaClick(aluno: AlunoDTO?)
    }

    init {
        listaFiltrada = ArrayList(listaOriginal)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CriancaViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_crianca, parent, false)
        return CriancaViewHolder(view)
    }

    override fun onBindViewHolder(holder: CriancaViewHolder, position: Int) {
        val aluno = listaFiltrada[position]
        holder.tvNome.text = aluno.nomeAluno
        // Aqui pegamos o nome da escola do Enum
        holder.tvEscola.text =
            if (aluno.escola != null) aluno.escola.toString() else "Escola não informada"
        holder.tvPeriodo.text = aluno.periodo
        holder.itemView.setOnClickListener { v: View? ->
            listener.onCriancaClick(
                aluno
            )
        }
    }

    override fun getItemCount(): Int {
        return listaFiltrada.size
    }

    // --- LÓGICA DE FILTRO (Busca Nome, Escola e Período) ---
    override fun getFilter(): Filter {
        return object : Filter() {
            override fun performFiltering(constraint: CharSequence): FilterResults {
                val query = constraint.toString().lowercase(Locale.getDefault()).trim { it <= ' ' }
                val filteredList: MutableList<AlunoDTO> = ArrayList()
                if (query.isEmpty()) {
                    filteredList.addAll(listaOriginal)
                } else {
                    for (aluno in listaOriginal) {
                        // Verifica se o texto digitado está no nome, na escola ou no período
                        val matchesNome =
                            aluno.nomeAluno.lowercase(Locale.getDefault()).contains(query)
                        val matchesEscola =
                            aluno.escola != null && aluno.escola.toString().lowercase(
                                Locale.getDefault()
                            ).contains(query)
                        val matchesPeriodo = aluno.periodo != null && aluno.periodo.lowercase(
                            Locale.getDefault()
                        ).contains(query)
                        if (matchesNome || matchesEscola || matchesPeriodo) {
                            filteredList.add(aluno)
                        }
                    }
                }
                val results = FilterResults()
                results.values = filteredList
                return results
            }

            override fun publishResults(constraint: CharSequence, results: FilterResults) {
                listaFiltrada.clear()
                listaFiltrada.addAll((results.values as List<AlunoDTO>))
                notifyDataSetChanged()
            }
        }
    }

    class CriancaViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        var tvNome: TextView
        var tvEscola: TextView
        var tvPeriodo: TextView

        init {
            tvNome = itemView.findViewById(R.id.txtNomeCrianca)
            tvEscola = itemView.findViewById(R.id.txtEscolaCrianca)
            tvPeriodo = itemView.findViewById(R.id.txtPeriodoCrianca)
        }
    }
}