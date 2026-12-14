package io.github.gvpoliveira.apptreino.offline;

import io.github.gvpoliveira.apptreino.TesteDeIntegracao;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** GET /sw.js: o service worker com a versão e a lista de arquivos preenchidas. */
class ServiceWorkerTest extends TesteDeIntegracao {

    @Test
    void entregaAVersaoEOsArquivosDasTelasSemLogin() throws Exception {
        String sw = mvc.perform(get("/sw.js"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-cache"))
                .andReturn().getResponse().getContentAsString();

        assertThat(sw).containsPattern("const VERSAO = \"[0-9a-f]{12}\";")
                .doesNotContain("/*VERSAO*/")
                .doesNotContain("/*ARQUIVOS*/");
        String arquivos = sw.substring(sw.indexOf("const ARQUIVOS = ["), sw.indexOf("];", sw.indexOf("const ARQUIVOS")));
        assertThat(arquivos).contains("\"login.html\"", "\"aluno/treino.html\"", "\"js/api.js\"", "\"css/style.css\"")
                .doesNotContain("\"sw.js\"")
                .doesNotContain("telas.html");
    }

    @Test
    void aVersaoNaoMudaEntreUmPedidoEOutro() throws Exception {
        String primeiro = mvc.perform(get("/sw.js")).andReturn().getResponse().getContentAsString();
        String segundo = mvc.perform(get("/sw.js")).andReturn().getResponse().getContentAsString();

        assertThat(segundo).isEqualTo(primeiro);
    }
}
