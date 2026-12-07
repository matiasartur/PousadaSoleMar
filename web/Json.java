package web;

import java.util.List;
import java.util.Map;

/**
 * Converte objetos simples do Java em texto JSON, que é o formato que o
 * navegador entende. Aceita String, números, Boolean, null, Map (vira um
 * objeto {...}) e List (vira uma lista [...]), inclusive um dentro do outro.
 * Feito à mão para o projeto não depender de bibliotecas externas.
 */

public class Json {

    public static String converter(Object valor) {
        StringBuilder texto = new StringBuilder();
        escrever(valor, texto);
        return texto.toString();
    }

    private static void escrever(Object valor, StringBuilder texto) {

        if (valor == null) {
            texto.append("null");

        } else if (valor instanceof String) {
            escreverTexto((String) valor, texto);

        } else if (valor instanceof Number || valor instanceof Boolean) {
            texto.append(valor);

        } else if (valor instanceof Map) {
            texto.append('{');
            boolean primeiro = true;
            for (Map.Entry<?, ?> item : ((Map<?, ?>) valor).entrySet()) {
                if (!primeiro) {
                    texto.append(',');
                }
                escreverTexto(String.valueOf(item.getKey()), texto);
                texto.append(':');
                escrever(item.getValue(), texto);
                primeiro = false;
            }
            texto.append('}');

        } else if (valor instanceof List) {
            texto.append('[');
            boolean primeiro = true;
            for (Object item : (List<?>) valor) {
                if (!primeiro) {
                    texto.append(',');
                }
                escrever(item, texto);
                primeiro = false;
            }
            texto.append(']');

        } else {
            escreverTexto(valor.toString(), texto);
        }
    }

    // coloca o texto entre aspas, protegendo aspas, barras e caracteres especiais
    private static void escreverTexto(String valor, StringBuilder texto) {
        texto.append('"');
        for (char c : valor.toCharArray()) {
            switch (c) {
                case '"':
                    texto.append("\\\"");
                    break;
                case '\\':
                    texto.append("\\\\");
                    break;
                case '\n':
                    texto.append("\\n");
                    break;
                case '\r':
                    texto.append("\\r");
                    break;
                case '\t':
                    texto.append("\\t");
                    break;
                default:
                    if (c < 0x20 || c == '<' || c == '>' || c == '&') {
                        texto.append(String.format("\\u%04x", (int) c));
                    } else {
                        texto.append(c);
                    }
            }
        }
        texto.append('"');
    }

    /*
     * equals e toString exigidos pelo trabalho. Esta classe só tem métodos
     * estáticos, então dois objetos Json são sempre iguais entre si.
     */
    @Override
    public boolean equals(Object obj) {
        return obj != null && getClass() == obj.getClass();
    }

    @Override
    public int hashCode() {
        return Json.class.hashCode();
    }

    @Override
    public String toString() {
        return "Json: converte mapas e listas em texto JSON";
    }
}
