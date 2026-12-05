package br.pucminas.sd.cinerest;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.net.URL;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JEditorPane;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

/**
 * Janela principal do cliente desktop.
 *
 * Toda chamada à API roda fora da thread da interface (SwingWorker),
 * para a janela não travar enquanto espera a resposta HTTP.
 */
public class JanelaPrincipal extends JFrame {

    private enum Modo { POPULARES, EM_CARTAZ, BUSCA }

    private final TmdbClient api;

    private final JTextField campoBusca = new JTextField(28);
    private final JButton botaoBuscar = new JButton("Buscar");
    private final JButton botaoPopulares = new JButton("Populares");
    private final JButton botaoCartaz = new JButton("Em cartaz (BR)");

    private final DefaultListModel<Filme> modeloLista = new DefaultListModel<>();
    private final JList<Filme> lista = new JList<>(modeloLista);
    private final JButton botaoAnterior = new JButton("◀ Anterior");
    private final JButton botaoProxima = new JButton("Próxima ▶");
    private final JLabel rotuloPagina = new JLabel(" ", SwingConstants.CENTER);

    private final JLabel poster = new JLabel("", SwingConstants.CENTER);
    private final JEditorPane detalhes = new JEditorPane("text/html", "");
    private final JTextArea areaLog = new JTextArea(7, 80);

    private Modo modo = Modo.POPULARES;
    private String textoBusca = "";
    private int pagina = 1;
    private int totalPaginas = 1;
    /** Evita que uma resposta antiga sobrescreva o filme selecionado mais recentemente. */
    private final AtomicInteger geracaoDetalhes = new AtomicInteger();

    public JanelaPrincipal(TmdbClient api) {
        super("CineREST — Cliente da API REST da TMDB");
        this.api = api;
        api.setLog(msg -> SwingUtilities.invokeLater(() -> registrar(msg)));
        montarTela();
        ligarEventos();
        carregarLista(Modo.POPULARES, "", 1);
    }

    // ===================== Montagem da tela =====================

    private void montarTela() {
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1100, 760);
        setLocationRelativeTo(null);

        JPanel topo = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        topo.add(new JLabel("Título do filme:"));
        topo.add(campoBusca);
        topo.add(botaoBuscar);
        topo.add(new JLabel("   |   "));
        topo.add(botaoPopulares);
        topo.add(botaoCartaz);

        lista.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        lista.setFont(lista.getFont().deriveFont(14f));
        JPanel navegacao = new JPanel(new BorderLayout());
        navegacao.add(botaoAnterior, BorderLayout.WEST);
        navegacao.add(rotuloPagina, BorderLayout.CENTER);
        navegacao.add(botaoProxima, BorderLayout.EAST);
        JPanel esquerda = new JPanel(new BorderLayout(4, 4));
        esquerda.setBorder(BorderFactory.createTitledBorder("Resultados"));
        esquerda.add(new JScrollPane(lista), BorderLayout.CENTER);
        esquerda.add(navegacao, BorderLayout.SOUTH);
        esquerda.setPreferredSize(new Dimension(380, 400));

        poster.setPreferredSize(new Dimension(250, 375));
        poster.setVerticalAlignment(SwingConstants.TOP);
        detalhes.setEditable(false);
        detalhes.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        detalhes.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        detalhes.setText(html("<p style='color:gray'>Selecione um filme na lista para ver os detalhes.</p>"));
        JPanel direita = new JPanel(new BorderLayout(10, 0));
        direita.setBorder(BorderFactory.createTitledBorder("Detalhes do filme"));
        direita.add(poster, BorderLayout.WEST);
        direita.add(new JScrollPane(detalhes), BorderLayout.CENTER);

        JSplitPane meio = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, esquerda, direita);
        meio.setResizeWeight(0.3);

        areaLog.setEditable(false);
        areaLog.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        areaLog.setBackground(new Color(30, 30, 30));
        areaLog.setForeground(new Color(140, 230, 140));
        JScrollPane rolagemLog = new JScrollPane(areaLog);
        rolagemLog.setBorder(BorderFactory.createTitledBorder("Log das requisições HTTP à API REST"));

        JPanel conteudo = new JPanel(new BorderLayout(6, 6));
        conteudo.setBorder(BorderFactory.createEmptyBorder(4, 6, 6, 6));
        conteudo.add(topo, BorderLayout.NORTH);
        conteudo.add(meio, BorderLayout.CENTER);
        conteudo.add(rolagemLog, BorderLayout.SOUTH);
        setContentPane(conteudo);

        JLabel atribuicao = new JLabel("Dados e imagens: The Movie Database (TMDB). "
                + "Este produto usa a API da TMDB, mas não é endossado nem certificado pela TMDB.");
        atribuicao.setFont(atribuicao.getFont().deriveFont(11f));
        atribuicao.setForeground(Color.GRAY);
        topo.add(atribuicao);
        topo.setPreferredSize(new Dimension(1000, 70));
    }

    private void ligarEventos() {
        botaoBuscar.addActionListener(e -> buscar());
        campoBusca.addActionListener(e -> buscar());
        botaoPopulares.addActionListener(e -> carregarLista(Modo.POPULARES, "", 1));
        botaoCartaz.addActionListener(e -> carregarLista(Modo.EM_CARTAZ, "", 1));
        botaoAnterior.addActionListener(e -> carregarLista(modo, textoBusca, pagina - 1));
        botaoProxima.addActionListener(e -> carregarLista(modo, textoBusca, pagina + 1));
        lista.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && lista.getSelectedValue() != null) {
                carregarDetalhes(lista.getSelectedValue());
            }
        });
    }

    private void buscar() {
        String texto = campoBusca.getText().trim();
        if (texto.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Digite o título (ou parte do título) de um filme.");
            return;
        }
        carregarLista(Modo.BUSCA, texto, 1);
    }

    // ===================== Chamadas à API =====================

    private void carregarLista(Modo novoModo, String texto, int novaPagina) {
        ocupado(true);
        new SwingWorker<TmdbClient.Pagina, Void>() {
            @Override
            protected TmdbClient.Pagina doInBackground() throws Exception {
                switch (novoModo) {
                    case EM_CARTAZ: return api.emCartaz(novaPagina);
                    case BUSCA: return api.buscar(texto, novaPagina);
                    default: return api.populares(novaPagina);
                }
            }

            @Override
            protected void done() {
                ocupado(false);
                try {
                    TmdbClient.Pagina p = get();
                    modo = novoModo;
                    textoBusca = texto;
                    pagina = Math.max(1, p.pagina);
                    totalPaginas = Math.max(1, p.totalPaginas);
                    modeloLista.clear();
                    for (Filme f : p.filmes) {
                        modeloLista.addElement(f);
                    }
                    String titulo;
                    switch (novoModo) {
                        case EM_CARTAZ: titulo = "Em cartaz"; break;
                        case BUSCA: titulo = "Busca: \"" + texto + "\""; break;
                        default: titulo = "Populares";
                    }
                    rotuloPagina.setText(String.format("<html><center>%s<br>página %d de %d (%d filmes)</center></html>",
                            escapar(titulo), pagina, totalPaginas, p.totalResultados));
                    if (p.filmes.isEmpty()) {
                        detalhes.setText(html("<p>Nenhum filme encontrado.</p>"));
                        poster.setIcon(null);
                    } else {
                        lista.setSelectedIndex(0);
                    }
                } catch (Exception ex) {
                    mostrarErro(ex);
                }
                atualizarBotoesPagina();
            }
        }.execute();
    }

    private void carregarDetalhes(Filme filme) {
        final int minhaGeracao = geracaoDetalhes.incrementAndGet();
        detalhes.setText(html("<h2>" + escapar(filme.titulo) + "</h2><p style='color:gray'>Carregando detalhes…</p>"));
        poster.setIcon(null);
        poster.setText("carregando pôster…");

        new SwingWorker<Object[], Void>() {
            @Override
            protected Object[] doInBackground() throws Exception {
                Map<String, Object> d = api.detalhes(filme.id);   // GET /movie/{id}
                Map<String, Object> c = api.creditos(filme.id);   // GET /movie/{id}/credits
                return new Object[]{d, c};
            }

            @Override
            @SuppressWarnings("unchecked")
            protected void done() {
                if (minhaGeracao != geracaoDetalhes.get()) {
                    return; // o usuário já escolheu outro filme
                }
                try {
                    Object[] r = get();
                    detalhes.setText(montarHtmlDetalhes((Map<String, Object>) r[0], (Map<String, Object>) r[1]));
                    detalhes.setCaretPosition(0);
                } catch (Exception ex) {
                    mostrarErro(ex);
                }
            }
        }.execute();

        carregarPoster(filme.posterPath, minhaGeracao);
    }

    /** Baixa o pôster (GET na URL de imagem da TMDB) e mostra na tela. */
    private void carregarPoster(String caminho, int minhaGeracao) {
        if (caminho == null || caminho.isEmpty()) {
            poster.setText("(sem pôster)");
            return;
        }
        new SwingWorker<ImageIcon, Void>() {
            @Override
            protected ImageIcon doInBackground() throws Exception {
                String url = TmdbClient.urlImagem(caminho, "w342");
                long t = System.currentTimeMillis();
                BufferedImage img = ImageIO.read(new URL(url));
                SwingUtilities.invokeLater(() -> registrar("GET " + url + "  ->  imagem ("
                        + (System.currentTimeMillis() - t) + " ms)"));
                if (img == null) {
                    return null;
                }
                int largura = 250;
                int altura = img.getHeight() * largura / img.getWidth();
                return new ImageIcon(img.getScaledInstance(largura, altura, Image.SCALE_SMOOTH));
            }

            @Override
            protected void done() {
                if (minhaGeracao != geracaoDetalhes.get()) {
                    return;
                }
                try {
                    ImageIcon icone = get();
                    poster.setText(icone == null ? "(sem pôster)" : "");
                    poster.setIcon(icone);
                } catch (Exception ex) {
                    poster.setText("(falha ao baixar pôster)");
                }
            }
        }.execute();
    }

    // ===================== Formatação =====================

    private String montarHtmlDetalhes(Map<String, Object> d, Map<String, Object> c) {
        StringBuilder sb = new StringBuilder();
        String ano = Json.str(d, "release_date");
        ano = ano.length() >= 4 ? ano.substring(0, 4) : "s/d";
        sb.append("<h2 style='margin-bottom:2px'>").append(escapar(Json.str(d, "title")))
          .append(" <span style='color:gray'>(").append(ano).append(")</span></h2>");
        if (!Json.str(d, "original_title").equals(Json.str(d, "title"))) {
            sb.append("<div style='color:gray'>Título original: ")
              .append(escapar(Json.str(d, "original_title"))).append("</div>");
        }
        String tagline = Json.str(d, "tagline");
        if (!tagline.isEmpty()) {
            sb.append("<p><i>").append(escapar(tagline)).append("</i></p>");
        }

        List<String> generos = new ArrayList<>();
        for (Object g : Json.lista(d, "genres")) {
            generos.add(Json.str(Json.obj(g), "name"));
        }
        int duracao = Json.inteiro(d, "runtime");

        sb.append("<table cellpadding='2'>");
        linha(sb, "Nota", String.format("★ %.1f / 10 (%d votos)", Json.num(d, "vote_average"), Json.inteiro(d, "vote_count")));
        linha(sb, "Lançamento", formatarData(Json.str(d, "release_date")));
        if (duracao > 0) {
            linha(sb, "Duração", (duracao / 60) + "h " + (duracao % 60) + "min");
        }
        if (!generos.isEmpty()) {
            linha(sb, "Gêneros", String.join(", ", generos));
        }
        String diretores = diretores(c);
        if (!diretores.isEmpty()) {
            linha(sb, "Direção", diretores);
        }
        linha(sb, "ID TMDB", String.valueOf(Json.inteiro(d, "id")));
        sb.append("</table>");

        String sinopse = Json.str(d, "overview");
        sb.append("<h3>Sinopse</h3><p>")
          .append(sinopse.isEmpty() ? "<span style='color:gray'>Sinopse não disponível em português.</span>" : escapar(sinopse))
          .append("</p>");

        List<Object> elenco = Json.lista(c, "cast");
        if (!elenco.isEmpty()) {
            sb.append("<h3>Elenco principal</h3><ul>");
            for (int i = 0; i < Math.min(8, elenco.size()); i++) {
                Map<String, Object> ator = Json.obj(elenco.get(i));
                sb.append("<li><b>").append(escapar(Json.str(ator, "name"))).append("</b>");
                String personagem = Json.str(ator, "character");
                if (!personagem.isEmpty()) {
                    sb.append(" como ").append(escapar(personagem));
                }
                sb.append("</li>");
            }
            sb.append("</ul>");
        }
        return html(sb.toString());
    }

    private static String diretores(Map<String, Object> creditos) {
        List<String> nomes = new ArrayList<>();
        for (Object o : Json.lista(creditos, "crew")) {
            Map<String, Object> p = Json.obj(o);
            if ("Director".equals(Json.str(p, "job"))) {
                nomes.add(Json.str(p, "name"));
            }
        }
        return escapar(String.join(", ", nomes));
    }

    private static void linha(StringBuilder sb, String rotulo, String valor) {
        sb.append("<tr><td><b>").append(rotulo).append(":</b></td><td>").append(valor).append("</td></tr>");
    }

    private static String formatarData(String iso) {
        if (iso.length() == 10) {
            return iso.substring(8, 10) + "/" + iso.substring(5, 7) + "/" + iso.substring(0, 4);
        }
        return "não informado";
    }

    private static String html(String corpo) {
        return "<html><body style='font-family:sans-serif; font-size:13pt; margin:6px'>" + corpo + "</body></html>";
    }

    static String escapar(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    // ===================== Utilitários da tela =====================

    private void registrar(String msg) {
        areaLog.append("[" + LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")) + "] " + msg + "\n");
        areaLog.setCaretPosition(areaLog.getDocument().getLength());
    }

    private void ocupado(boolean sim) {
        setCursor(sim ? Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR) : Cursor.getDefaultCursor());
        botaoBuscar.setEnabled(!sim);
        botaoPopulares.setEnabled(!sim);
        botaoCartaz.setEnabled(!sim);
        botaoAnterior.setEnabled(false);
        botaoProxima.setEnabled(false);
    }

    private void atualizarBotoesPagina() {
        botaoAnterior.setEnabled(pagina > 1);
        // a API da TMDB limita a paginação em 500 páginas
        botaoProxima.setEnabled(pagina < Math.min(totalPaginas, 500));
    }

    private void mostrarErro(Exception ex) {
        Throwable causa = ex.getCause() != null ? ex.getCause() : ex;
        JOptionPane.showMessageDialog(this, causa.getMessage(), "Erro ao acessar a API", JOptionPane.ERROR_MESSAGE);
    }
}
