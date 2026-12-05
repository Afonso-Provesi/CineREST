package br.pucminas.sd.cinerest;

import java.io.File;
import java.util.List;
import java.util.Map;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * CineREST — cliente desktop (Java Swing) que consome a API REST da TMDB.
 *
 * Execução:
 *   java -jar CineREST.jar            abre a janela
 *   java -jar CineREST.jar --teste    faz o teste operacional no terminal (sem janela)
 */
public final class CineREST {

    private CineREST() {
    }

    public static void main(String[] args) {
        boolean modoTeste = args.length > 0 && args[0].equalsIgnoreCase("--teste");
        if (modoTeste) {
            System.exit(testeOperacional(args.length > 1 ? args[1] : "Matrix"));
        }
        SwingUtilities.invokeLater(CineREST::abrirJanela);
    }

    private static void abrirJanela() {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (Exception ignorada) {
            // mantém o visual padrão
        }

        String chave = Config.lerChave();
        if (chave == null) {
            chave = JOptionPane.showInputDialog(null,
                    "Cole aqui a sua chave da API da TMDB (API Key v3 ou Read Access Token v4).\n"
                    + "Obtenha em: https://www.themoviedb.org/settings/api\n\n"
                    + "A chave será salva no arquivo config.properties.",
                    "CineREST — chave da API", JOptionPane.QUESTION_MESSAGE);
            if (chave == null || chave.isBlank()) {
                JOptionPane.showMessageDialog(null, "Sem a chave da API não é possível acessar a TMDB.");
                System.exit(0);
                return;
            }
            try {
                File f = Config.salvarChave(chave);
                System.out.println("Chave salva em " + f);
            } catch (Exception e) {
                System.err.println("Não foi possível salvar config.properties: " + e.getMessage());
            }
        }
        new JanelaPrincipal(new TmdbClient(chave)).setVisible(true);
    }

    /** Executa cada chamada GET uma vez e imprime o resultado no terminal. Retorna 0 se tudo deu certo. */
    static int testeOperacional(String busca) {
        System.out.println("=== CineREST — teste operacional da API REST da TMDB ===\n");
        String chave = Config.lerChave();
        if (chave == null) {
            System.out.println("ERRO: chave não encontrada. Defina TMDB_API_KEY ou crie o arquivo "
                    + Config.ARQUIVO + " com a linha:\n  " + Config.PROPRIEDADE + "=SUA_CHAVE");
            return 2;
        }
        TmdbClient api = new TmdbClient(chave);
        api.setLog(msg -> System.out.println("  " + msg));
        try {
            System.out.println("1) Filmes populares");
            TmdbClient.Pagina pop = api.populares(1);
            imprimir(pop.filmes, 5);

            System.out.println("\n2) Filmes em cartaz no Brasil");
            imprimir(api.emCartaz(1).filmes, 5);

            System.out.println("\n3) Busca por \"" + busca + "\"");
            TmdbClient.Pagina res = api.buscar(busca, 1);
            System.out.println("  " + res.totalResultados + " resultado(s)");
            imprimir(res.filmes, 5);

            Filme alvo = !res.filmes.isEmpty() ? res.filmes.get(0) : pop.filmes.get(0);
            System.out.println("\n4) Detalhes do filme id=" + alvo.id);
            Map<String, Object> d = api.detalhes(alvo.id);
            System.out.println("  Título: " + Json.str(d, "title") + " | Duração: " + Json.inteiro(d, "runtime")
                    + " min | Nota: " + Json.num(d, "vote_average"));

            System.out.println("\n5) Elenco do filme id=" + alvo.id);
            List<Object> elenco = Json.lista(api.creditos(alvo.id), "cast");
            for (int i = 0; i < Math.min(5, elenco.size()); i++) {
                Map<String, Object> a = Json.obj(elenco.get(i));
                System.out.println("  - " + Json.str(a, "name") + " como " + Json.str(a, "character"));
            }
            System.out.println("\nTESTE CONCLUÍDO COM SUCESSO: todas as chamadas GET responderam HTTP 200.");
            return 0;
        } catch (TmdbClient.TmdbException e) {
            System.out.println("\nFALHA NO TESTE: " + e.getMessage());
            return 1;
        }
    }

    private static void imprimir(List<Filme> filmes, int max) {
        for (int i = 0; i < Math.min(max, filmes.size()); i++) {
            Filme f = filmes.get(i);
            System.out.printf("  - %s (%s) - nota %.1f%n", f.titulo, f.ano(), f.nota);
        }
    }
}
