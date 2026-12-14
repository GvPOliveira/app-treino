package io.github.gvpoliveira.apptreino.offline;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Entrega o service worker (docs/sw.js) com duas informações preenchidas pelo servidor:
 * <ul>
 *   <li>a lista de arquivos das telas, que o celular guarda pra abrir o app na hora e sem internet;</li>
 *   <li>a versão: um hash do conteúdo desses arquivos.</li>
 * </ul>
 * Quando um deploy muda qualquer arquivo, a versão muda, o sw.js fica diferente e o navegador
 * instala o novo, que baixa tudo de novo. Sem isso, o celular continuaria com as telas antigas.
 * <p>
 * Tudo é calculado uma vez, quando o app sobe: os arquivos estão dentro do .jar e não mudam
 * até o próximo deploy.
 */
@RestController
public class ServiceWorkerController {

    /** Arquivos que não vão pro cache: o próprio service worker e o mapa de telas de desenvolvimento. */
    private static final List<String> FORA_DO_CACHE = List.of("sw.js", "telas.html");

    private final String conteudo;

    public ServiceWorkerController(ResourcePatternResolver recursos) throws IOException {
        Map<String, byte[]> arquivos = arquivosDasTelas(recursos);
        String modelo = new String(ler(recursos.getResource("classpath:/static/sw.js")), StandardCharsets.UTF_8);
        this.conteudo = modelo
                .replace("/*VERSAO*/null", "\"" + versao(arquivos) + "\"")
                .replace("/*ARQUIVOS*/[]", listaEmJson(arquivos));
    }

    @GetMapping(value = "/sw.js", produces = "text/javascript")
    public ResponseEntity<String> serviceWorker() {
        // no-cache: o navegador sempre confere se mudou (é assim que ele descobre uma versão nova)
        return ResponseEntity.ok().cacheControl(CacheControl.noCache()).body(conteudo);
    }

    /** Caminho relativo ("aluno/inicio.html") -> conteúdo, em ordem alfabética (o hash não muda de uma subida pra outra). */
    private static Map<String, byte[]> arquivosDasTelas(ResourcePatternResolver recursos) throws IOException {
        Map<String, byte[]> arquivos = new TreeMap<>();
        for (Resource recurso : recursos.getResources("classpath:/static/**")) {
            if (!recurso.isReadable() || recurso.getURL().toString().endsWith("/")) {
                continue; // pasta
            }
            String url = recurso.getURL().toString();
            String caminho = url.substring(url.lastIndexOf("/static/") + "/static/".length());
            if (!caminho.isEmpty() && !FORA_DO_CACHE.contains(caminho)) {
                arquivos.put(caminho, ler(recurso));
            }
        }
        return arquivos;
    }

    private static String versao(Map<String, byte[]> arquivos) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            arquivos.forEach((caminho, bytes) -> {
                sha.update(caminho.getBytes(StandardCharsets.UTF_8));
                sha.update(bytes);
            });
            return HexFormat.of().formatHex(sha.digest()).substring(0, 12);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // todo Java tem SHA-256
        }
    }

    private static String listaEmJson(Map<String, byte[]> arquivos) {
        List<String> itens = new ArrayList<>();
        for (String caminho : arquivos.keySet()) {
            itens.add("\"" + caminho.replace("\\", "\\\\").replace("\"", "\\\"") + "\"");
        }
        return "[" + String.join(", ", itens) + "]";
    }

    private static byte[] ler(Resource recurso) {
        try (InputStream in = recurso.getInputStream()) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
