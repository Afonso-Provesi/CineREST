package br.pucminas.sd.cinerest;

import java.util.Map;

/** Representação resumida de um filme, como vem nas listas da API (busca, populares, em cartaz). */
public class Filme {

    public final int id;
    public final String titulo;
    public final String tituloOriginal;
    public final String dataLancamento;
    public final double nota;
    public final int votos;
    public final String sinopse;
    public final String posterPath;

    public Filme(Map<String, Object> json) {
        this.id = Json.inteiro(json, "id");
        this.titulo = Json.str(json, "title");
        this.tituloOriginal = Json.str(json, "original_title");
        this.dataLancamento = Json.str(json, "release_date");
        this.nota = Json.num(json, "vote_average");
        this.votos = Json.inteiro(json, "vote_count");
        this.sinopse = Json.str(json, "overview");
        this.posterPath = Json.str(json, "poster_path");
    }

    public String ano() {
        return dataLancamento.length() >= 4 ? dataLancamento.substring(0, 4) : "s/d";
    }

    /** Texto mostrado na lista da janela. */
    @Override
    public String toString() {
        return String.format("%s (%s)  ★ %.1f", titulo, ano(), nota);
    }
}
