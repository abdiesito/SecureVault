package mx.uv.fei.securevault.cliente.vista;

import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.junit.Test;

/** Contraste WCAG 2.1 AA de la paleta (D-005c). */
public class EstiloTest {

    private static Map<String, String> paleta() throws Exception {
        try (BufferedReader lector = new BufferedReader(new InputStreamReader(
                EstiloTest.class.getResourceAsStream("estilosSecureVault.css"), StandardCharsets.UTF_8))) {
            Matcher color = Pattern.compile("(-sv-[a-z-]+):\\s*(#[0-9a-fA-F]{6});")
                    .matcher(lector.lines().collect(Collectors.joining("\n")));
            Map<String, String> colores = new HashMap<>();
            while (color.find()) {
                colores.put(color.group(1), color.group(2));
            }
            return colores;
        }
    }

    private static double luminancia(String hex) {
        double[] canales = new double[3];
        for (int i = 0; i < 3; i++) {
            double c = Integer.parseInt(hex.substring(1 + 2 * i, 3 + 2 * i), 16) / 255.0;
            canales[i] = c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * canales[0] + 0.7152 * canales[1] + 0.0722 * canales[2];
    }

    private static double contraste(String uno, String otro) {
        double a = luminancia(uno);
        double b = luminancia(otro);
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    @Test
    public void textoYControlesCumplenElContrasteMinimo() throws Exception {
        Map<String, String> c = paleta();

        assertTrue(contraste(c.get("-sv-texto"), c.get("-sv-fondo")) >= 4.5);
        assertTrue(contraste(c.get("-sv-error"), c.get("-sv-fondo")) >= 4.5);
        assertTrue(contraste(c.get("-sv-sobre-primario"), c.get("-sv-primario")) >= 4.5);
        assertTrue(contraste(c.get("-sv-borde"), c.get("-sv-fondo")) >= 3);
        assertTrue(contraste(c.get("-sv-foco"), c.get("-sv-fondo")) >= 3);
    }
}
