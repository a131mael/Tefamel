package aaf.com.br.tefamel.models;

import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.android.gms.maps.model.Polyline;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Omitindo imports de Android Views (TextView, CheckBox) para focar na lógica de rastreamento.

public class Carro implements Serializable, Comparable<Carro> {

    // --- CAMPOS DE ESTADO EXISTENTES ---
    private MarkerOptions marker;
    private Date dataUltimaAtualizacao;
    private List<Coordenada> localizacoes = new ArrayList<>(); // Mantido como lista de trabalho
    private LatLng latLng;
    private String nomeNoMapa;
    private boolean ativo = false;
    private boolean desenharRota = true;
    private final int minutosDeOciocidade = 60;

    // --- NOVOS CAMPOS DE ESTADO E LÓGICA (Refatoração) ---

    // API/Identificação
    private Long vehicleId;
    private String lastFetchedTimestamp = null; // Para busca incremental (otimização)
    private String currentPeriodKey = null;     // Para rastrear a rota atual ("MANHA", "TARDE", "NOITE")

    // Histórico da Rota
    private final List<Coordenada> historicoCoordenadas = new ArrayList<>(); // Lista COMPLETA do período

    // Marcadores de Parada já desenhados no mapa
    private final Set<String> stopMarkers5Min = new HashSet<>();
    private final Set<Long> stopMarkersZeroSpeed = new HashSet<>();

    // Referências do Mapa
    private Marker markerNoMapa = null;      // Referência do marcador do veículo no mapa
    private Polyline rotaNoMapa = null;      // Referência da polilinha da rota no mapa

    // Construtor padrão
    public Carro() {
    }

    // --- MÉTODOS DE CONTROLE DA ROTA ---

    /**
     * Limpa o estado da rota deste carro, removendo as referências do mapa e resetando o histórico.
     * Deve ser chamado ao sair do horário de rota ou ao iniciar um novo período (MANHA -> TARDE).
     */
    public void resetEstadoRota() {
        // 1. Remove os elementos visuais do mapa
        if (this.rotaNoMapa != null) {
            this.rotaNoMapa.remove();
            this.rotaNoMapa = null;
        }
        if (this.markerNoMapa != null) {
            this.markerNoMapa.remove();
            this.markerNoMapa = null;
        }

        // 2. Limpa os dados de controle e histórico
        this.historicoCoordenadas.clear();
        this.stopMarkers5Min.clear();
        this.stopMarkersZeroSpeed.clear();
        this.lastFetchedTimestamp = null; // Reseta a busca incremental
        // O currentPeriodKey será atualizado pela Activity na próxima checagem
    }

    // --- GETTERS & SETTERS (Completo para todos os campos) ---

    // Existente
    public MarkerOptions getMarker() { return marker; }
    public void setMarker(MarkerOptions marker) { this.marker = marker; }

    public Date getDataUltimaAtualizacao() { return dataUltimaAtualizacao; }
    public void setDataUltimaAtualizacao(Date dataUltimaAtualizacao) { this.dataUltimaAtualizacao = dataUltimaAtualizacao; }

    public List<Coordenada> getLocalizacoes() { return localizacoes; }
    public void setLocalizacoes(List<Coordenada> localizacoes) { this.localizacoes = localizacoes; }

    public LatLng getLatLng() { return latLng; }
    public void setLatLng(LatLng latLng) { this.latLng = latLng; }

    public String getNomeNoMapa() { return nomeNoMapa; }
    public void setNomeNoMapa(String nomeNoMapa) { this.nomeNoMapa = nomeNoMapa; }

    public boolean isAtivo() { return ativo; }
    public void setAtivo(boolean ativo) { this.ativo = ativo; }

    public boolean isDesenharRota() { return desenharRota; }
    public void setDesenharRota(boolean desenharRota) { this.desenharRota = desenharRota; }

    public int getMinutosDeOciocidade() { return minutosDeOciocidade; }

    // Novos Campos de Lógica
    public Long getVehicleId() { return vehicleId; }
    public void setVehicleId(Long vehicleId) { this.vehicleId = vehicleId; }

    public String getLastFetchedTimestamp() { return lastFetchedTimestamp; }
    public void setLastFetchedTimestamp(String lastFetchedTimestamp) { this.lastFetchedTimestamp = lastFetchedTimestamp; }

    public String getCurrentPeriodKey() { return currentPeriodKey; }
    public void setCurrentPeriodKey(String currentPeriodKey) { this.currentPeriodKey = currentPeriodKey; }

    // Histórico e Referências do Mapa
    public List<Coordenada> getHistoricoCoordenadas() { return historicoCoordenadas; }
    // Não precisa de set, pois a lista deve ser modificada diretamente com .add ou .addAll

    public Set<String> getStopMarkers5Min() { return stopMarkers5Min; }
    // Não precisa de set

    public Set<Long> getStopMarkersZeroSpeed() { return stopMarkersZeroSpeed; }
    // Não precisa de set

    public Marker getMarkerNoMapa() { return markerNoMapa; }
    public void setMarkerNoMapa(Marker markerNoMapa) { this.markerNoMapa = markerNoMapa; }

    public Polyline getRotaNoMapa() { return rotaNoMapa; }
    public void setRotaNoMapa(Polyline rotaNoMapa) { this.rotaNoMapa = rotaNoMapa; }

    // --- OUTROS MÉTODOS ---

    @Override
    public int compareTo(Carro other) {
        // Implementação de comparação, se necessária para ordenação.
        if (this.nomeNoMapa != null && other.nomeNoMapa != null) {
            return this.nomeNoMapa.compareTo(other.nomeNoMapa);
        }
        return 0;
    }
}