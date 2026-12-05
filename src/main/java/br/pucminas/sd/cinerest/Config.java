package br.pucminas.sd.cinerest;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Properties;

/**
 * Lê e grava a chave da API da TMDB.
 *
 * Ordem de busca:
 *  1. variável de ambiente TMDB_API_KEY;
 *  2. arquivo config.properties na pasta onde o programa foi executado;
 *  3. arquivo config.properties ao lado do CineREST.jar.
 * Se nada for encontrado, a janela pede a chave e a salva em config.properties.
 */
public final class Config {

    public static final String ARQUIVO = "config.properties";
    public static final String PROPRIEDADE = "tmdb.api.key";

    private Config() {
    }

    public static String lerChave() {
        String env = System.getenv("TMDB_API_KEY");
        if (env != null && !env.isBlank()) {
            return env.trim();
        }
        for (File f : candidatos()) {
            String chave = lerDe(f);
            if (chave != null) {
                return chave;
            }
        }
        return null;
    }

    public static File salvarChave(String chave) throws IOException {
        File destino = new File(ARQUIVO);
        Properties p = new Properties();
        p.setProperty(PROPRIEDADE, chave.trim());
        try (OutputStream out = new FileOutputStream(destino)) {
            p.store(out, "Chave da API da TMDB (https://www.themoviedb.org/settings/api)");
        }
        return destino.getAbsoluteFile();
    }

    private static File[] candidatos() {
        File local = new File(ARQUIVO);
        try {
            File jar = new File(Config.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            File pasta = jar.isFile() ? jar.getParentFile() : jar;
            return new File[]{local, new File(pasta, ARQUIVO), new File(pasta.getParentFile(), ARQUIVO)};
        } catch (Exception e) {
            return new File[]{local};
        }
    }

    private static String lerDe(File f) {
        if (f == null || !f.isFile()) {
            return null;
        }
        Properties p = new Properties();
        try (InputStream in = new FileInputStream(f)) {
            p.load(in);
        } catch (IOException e) {
            return null;
        }
        String v = p.getProperty(PROPRIEDADE, "").trim();
        if (v.isEmpty() || v.startsWith("COLOQUE")) {
            return null;
        }
        return v;
    }
}
