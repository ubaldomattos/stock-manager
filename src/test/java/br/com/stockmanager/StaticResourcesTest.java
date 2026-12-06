package br.com.stockmanager;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Garante que a interface web é servida pela própria aplicação. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StaticResourcesTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void rootServesTheSinglePageApp() throws Exception {
        mvc.perform(get("/")).andExpect(forwardedUrl("index.html"));
        mvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<title>Stock Manager</title>")))
                .andExpect(content().string(containsString("js/app.js")));
    }

    @Test
    void servesScriptsAndStyles() throws Exception {
        for (String path : new String[] {
                "/css/styles.css", "/js/theme-init.js", "/js/app.js", "/js/api.js", "/js/ui.js",
                "/js/pages/dashboard.js", "/js/pages/products.js", "/js/pages/categories.js",
                "/js/pages/movements.js", "/js/pages/movement-dialog.js", "/js/pages/reports.js", "/favicon.svg"}) {
            mvc.perform(get(path)).andExpect(status().isOk());
        }
    }

    @Test
    void unknownStaticResourceReturnsJsonNotFound() throws Exception {
        // jsonPath lê o corpo como UTF-8 (padrão do JSON); content().string() usaria ISO-8859-1.
        mvc.perform(get("/nao-existe.js"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Recurso não encontrado."));
    }
}
