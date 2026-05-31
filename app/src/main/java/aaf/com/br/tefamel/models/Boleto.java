package aaf.com.br.tefamel.models;

public class Boleto {
    private String titulo;
    private String vencimento;
    private String valor;

    public Boleto(String titulo, String vencimento, String valor) {
        this.titulo = titulo;
        this.vencimento = vencimento;
        this.valor = valor;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getVencimento() {
        return vencimento;
    }

    public String getValor() {
        return valor;
    }
}