package br.pucminas.sd.cinerest;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Cliente da API REST v3 da TMDB (The Movie Database).
 *
 * Todas as chamadas usam o método HTTP GET sobre recursos identificados por URL,
 * e recebem a representação do recurso em JSON.
 *
 * Autenticação:
 *  - Chave de API v3 (32 caracteres hexadecimais): enviada no parâmetro de consulta ?api_key=...
 *  - Token de leitura v4 (JWT, começa com "eyJ"): enviado no cabeçalho Authorization: Bearer ...
 */
public class TmdbClient {

    /** Pode ser trocada com -Dtmdb.url=... (usado só para testes com servidor simulado). */
    public static final String URL_BASE = System.getProperty("tmdb.url", "https://api.themoviedb.org/3");
    public static final String URL_IMAGENS = System.getProperty("tmdb.img", "https://image.tmdb.org/t/p/");
    private static final String IDIOMA = "pt-BR";

    private final String credencial;
    private final boolean usaBearer;
    private final HttpClient http;
    private Consumer<String> log = msg -> { };

    public TmdbClient(String credencial) {
        this.credencial = credencial.trim();
        this.usaBearer = this.credencial.startsWith("eyJ");
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    /** Define quem recebe as linhas de log de cada requisição (ex.: o painel da janela). */
    public void setLog(Consumer<String> log) {
        this.log = log;
    }

    // ================= Chamadas GET à API =================

    /** GET /movie/popular — filmes populares no momento. */
    public Pagina populares(int pagina) throws TmdbException {
        return pagina(get("/movie/popular", "page=" + pagina));
    }

    /** GET /movie/now_playing — filmes em cartaz nos cinemas do Brasil. */
    public Pagina emCartaz(int pagina) throws TmdbException {
        return pagina(get("/movie/now_playing", "region=BR&page=" + pagina));
    }

    /** GET /search/movie — busca filmes pelo título. */
    public Pagina buscar(String texto, int pagina) throws TmdbException {
        return pagina(get("/search/movie", "query=" + codifica(texto) + "&page=" + pagina));
    }

    /** GET /movie/{movie_id} — detalhes completos de um filme. */
    public Map<String, Object> detalhes(int idFilme) throws TmdbException {
        return get("/movie/" + idFilme, "");
    }

    /** GET /movie/{movie_id}/credits — elenco e equipe técnica de um filme. */
    public Map<String, Object> creditos(int idFilme) throws TmdbException {
        return get("/movie/" + idFilme + "/credits", "");
    }

    /** Monta a URL completa de uma imagem (pôster). Tamanhos: w92, w185, w342, w500, original. */
    public static String urlImagem(String caminho, String tamanho) {
        return URL_IMAGENS + tamanho + caminho;
    }

    // ================= Infraestrutura HTTP =================

    private Map<String, Object> get(String recurso, String parametros) throws TmdbException {
        StringBuilder query = new StringBuilder("language=" + IDIOMA);
        if (!parametros.isEmpty()) {
            query.append('&').append(parametros);
        }
        String urlSemChave = URL_BASE + recurso + "?" + query;
        String url = usaBearer ? urlSemChave : urlSemChave + "&api_key=" + codifica(credencial);

        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("Accept", "application/json")
                .GET();
        if (usaBearer) {
            req.header("Authorization", "Bearer " + credencial);
        }

        long inicio = System.currentTimeMillis();
        HttpResponse<String> resp;
        try {
            resp = http.send(req.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            log.accept("GET " + urlParaLog(urlSemChave) + "  ->  FALHA DE CONEXÃO: " + e.getMessage());
            throw new TmdbException("Não foi possível conectar à API da TMDB. Verifique sua internet.\n" + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TmdbException("Requisição interrompida.");
        }
        long ms = System.currentTimeMillis() - inicio;
        log.accept(String.format("GET %s  ->  HTTP %d (%d ms, %d bytes)",
                urlParaLog(urlSemChave), resp.statusCode(), ms, resp.body().length()));

        if (resp.statusCode() != 200) {
            String detalhe = "";
            try {
                detalhe = Json.str(Json.parseObjeto(resp.body()), "status_message");
            } catch (RuntimeException ignorada) {
                // corpo não era JSON
            }
            if (resp.statusCode() == 401) {
                throw new TmdbException("Chave de API inválida ou não informada (HTTP 401).\n" + detalhe);
            }
            throw new TmdbException("A API respondeu HTTP " + resp.statusCode() + ".\n" + detalhe);
        }
        try {
            return Json.parseObjeto(resp.body());
        } catch (RuntimeException e) {
            throw new TmdbException("Resposta da API em formato inesperado: " + e.getMessage());
        }
    }

    private String urlParaLog(String urlSemChave) {
        return urlSemChave + (usaBearer ? "  [Authorization: Bearer ***]" : "&api_key=***");
    }

    private static Pagina pagina(Map<String, Object> json) {
        List<Filme> filmes = new ArrayList<>();
        for (Object o : Json.lista(json, "results")) {
            filmes.add(new Filme(Json.obj(o)));
        }
        return new Pagina(filmes, Json.inteiro(json, "page"),
                Json.inteiro(json, "total_pages"), Json.inteiro(json, "total_results"));
    }

    private static String codifica(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    /** Uma página de resultados paginados da API. */
    public static class Pagina {
        public final List<Filme> filmes;
        public final int pagina;
        public final int totalPaginas;
        public final int totalResultados;

        public Pagina(List<Filme> filmes, int pagina, int totalPaginas, int totalResultados) {
            this.filmes = filmes;
            this.pagina = pagina;
            this.totalPaginas = totalPaginas;
            this.totalResultados = totalResultados;
        }
    }

    /** Erro de comunicação com a API, com mensagem pronta para mostrar ao usuário. */
    public static class TmdbException extends Exception {
        public TmdbException(String mensagem) {
            super(mensagem);
        }
    }
}
