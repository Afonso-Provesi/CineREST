package br.pucminas.sd.cinerest;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parser JSON mínimo (sem dependências externas).
 *
 * Converte o texto JSON devolvido pela API REST nos tipos Java:
 * objeto -> Map&lt;String,Object&gt;, array -> List&lt;Object&gt;,
 * string -> String, número -> Double, true/false -> Boolean, null -> null.
 */
public final class Json {

    private final String s;
    private int pos;

    private Json(String s) {
        this.s = s;
    }

    public static Object parse(String texto) {
        Json p = new Json(texto);
        p.espacos();
        Object valor = p.valor();
        p.espacos();
        if (p.pos != p.s.length()) {
            throw p.erro("conteúdo extra após o fim do JSON");
        }
        return valor;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseObjeto(String texto) {
        Object o = parse(texto);
        if (!(o instanceof Map)) {
            throw new IllegalArgumentException("JSON não é um objeto");
        }
        return (Map<String, Object>) o;
    }

    // ---------- utilitários de leitura segura ----------

    public static String str(Map<String, Object> m, String chave) {
        Object v = m.get(chave);
        return v == null ? "" : v.toString();
    }

    public static double num(Map<String, Object> m, String chave) {
        Object v = m.get(chave);
        return v instanceof Number ? ((Number) v).doubleValue() : 0;
    }

    public static int inteiro(Map<String, Object> m, String chave) {
        return (int) num(m, chave);
    }

    @SuppressWarnings("unchecked")
    public static List<Object> lista(Map<String, Object> m, String chave) {
        Object v = m.get(chave);
        return v instanceof List ? (List<Object>) v : new ArrayList<>();
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> obj(Object o) {
        return o instanceof Map ? (Map<String, Object>) o : new LinkedHashMap<>();
    }

    // ---------- parser ----------

    private Object valor() {
        if (pos >= s.length()) {
            throw erro("fim inesperado");
        }
        char c = s.charAt(pos);
        switch (c) {
            case '{': return objeto();
            case '[': return array();
            case '"': return string();
            case 't': literal("true"); return Boolean.TRUE;
            case 'f': literal("false"); return Boolean.FALSE;
            case 'n': literal("null"); return null;
            default:
                if (c == '-' || (c >= '0' && c <= '9')) {
                    return numero();
                }
                throw erro("caractere inesperado '" + c + "'");
        }
    }

    private Map<String, Object> objeto() {
        Map<String, Object> m = new LinkedHashMap<>();
        pos++; // {
        espacos();
        if (pega('}')) {
            return m;
        }
        while (true) {
            espacos();
            if (pos >= s.length() || s.charAt(pos) != '"') {
                throw erro("esperada chave entre aspas");
            }
            String chave = string();
            espacos();
            espera(':');
            espacos();
            m.put(chave, valor());
            espacos();
            if (pega('}')) {
                return m;
            }
            espera(',');
        }
    }

    private List<Object> array() {
        List<Object> l = new ArrayList<>();
        pos++; // [
        espacos();
        if (pega(']')) {
            return l;
        }
        while (true) {
            espacos();
            l.add(valor());
            espacos();
            if (pega(']')) {
                return l;
            }
            espera(',');
        }
    }

    private String string() {
        pos++; // aspas iniciais
        StringBuilder sb = new StringBuilder();
        while (true) {
            if (pos >= s.length()) {
                throw erro("string não terminada");
            }
            char c = s.charAt(pos++);
            if (c == '"') {
                return sb.toString();
            }
            if (c != '\\') {
                sb.append(c);
                continue;
            }
            if (pos >= s.length()) {
                throw erro("escape incompleto");
            }
            char e = s.charAt(pos++);
            switch (e) {
                case '"': sb.append('"'); break;
                case '\\': sb.append('\\'); break;
                case '/': sb.append('/'); break;
                case 'b': sb.append('\b'); break;
                case 'f': sb.append('\f'); break;
                case 'n': sb.append('\n'); break;
                case 'r': sb.append('\r'); break;
                case 't': sb.append('\t'); break;
                case 'u':
                    if (pos + 4 > s.length()) {
                        throw erro("escape \\u incompleto");
                    }
                    sb.append((char) Integer.parseInt(s.substring(pos, pos + 4), 16));
                    pos += 4;
                    break;
                default:
                    throw erro("escape inválido \\" + e);
            }
        }
    }

    private Double numero() {
        int ini = pos;
        if (s.charAt(pos) == '-') {
            pos++;
        }
        while (pos < s.length()) {
            char c = s.charAt(pos);
            if ((c >= '0' && c <= '9') || c == '.' || c == 'e' || c == 'E' || c == '+' || c == '-') {
                pos++;
            } else {
                break;
            }
        }
        try {
            return Double.valueOf(s.substring(ini, pos));
        } catch (NumberFormatException ex) {
            throw erro("número inválido");
        }
    }

    private void literal(String palavra) {
        if (!s.startsWith(palavra, pos)) {
            throw erro("esperado '" + palavra + "'");
        }
        pos += palavra.length();
    }

    private void espacos() {
        while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) {
            pos++;
        }
    }

    private boolean pega(char c) {
        if (pos < s.length() && s.charAt(pos) == c) {
            pos++;
            return true;
        }
        return false;
    }

    private void espera(char c) {
        if (!pega(c)) {
            throw erro("esperado '" + c + "'");
        }
    }

    private IllegalArgumentException erro(String msg) {
        return new IllegalArgumentException("JSON inválido na posição " + pos + ": " + msg);
    }
}
