package br.com.stockmanager.category;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Cada teste roda em uma transação que é desfeita ao final, mantendo o banco limpo entre eles. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CategoryApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void createsCategory() throws Exception {
        createCategory("Bebidas")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Bebidas"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    @Test
    void trimsNameBeforeSaving() throws Exception {
        createCategory("  Limpeza  ")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Limpeza"));
    }

    @Test
    void storesCreationDateAsText() throws Exception {
        createCategory("Frios").andExpect(status().isCreated());

        String type = jdbc.queryForObject(
                "SELECT typeof(created_at) FROM category WHERE name = 'Frios'", String.class);

        assertThat(type).isEqualTo("text");
    }

    @Test
    void rejectsBlankName() throws Exception {
        createCategory("   ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").value("O nome da categoria é obrigatório."));
    }

    @Test
    void rejectsTooLongName() throws Exception {
        createCategory("a".repeat(101))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.name").exists());
    }

    @Test
    void rejectsMalformedBody() throws Exception {
        mvc.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON).content("{nome"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Corpo da requisição inválido ou mal formatado."));
    }

    @Test
    void rejectsDuplicateNameIgnoringCase() throws Exception {
        createCategory("Papelaria").andExpect(status().isCreated());

        createCategory("PAPELARIA")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Já existe uma categoria com o nome 'PAPELARIA'."));
    }

    @Test
    void listsCategoriesSortedByName() throws Exception {
        createCategory("Zebra").andExpect(status().isCreated());
        createCategory("Abacaxi").andExpect(status().isCreated());

        mvc.perform(get("/api/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Abacaxi"))
                .andExpect(jsonPath("$[1].name").value("Zebra"));
    }

    @Test
    void listsCategoriesInPortugueseAlphabeticalOrder() throws Exception {
        createCategory("Utensílios").andExpect(status().isCreated());
        createCategory("Óleos").andExpect(status().isCreated());
        createCategory("bebidas").andExpect(status().isCreated());

        mvc.perform(get("/api/categories"))
                .andExpect(jsonPath("$[0].name").value("bebidas"))
                .andExpect(jsonPath("$[1].name").value("Óleos"))
                .andExpect(jsonPath("$[2].name").value("Utensílios"));
    }

    @Test
    void updatesCategory() throws Exception {
        long id = createAndGetId("Higiene");

        mvc.perform(put("/api/categories/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Higiene Pessoal\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Higiene Pessoal"));
    }

    @Test
    void allowsUpdatingCategoryKeepingItsOwnName() throws Exception {
        long id = createAndGetId("Ferramentas");

        mvc.perform(put("/api/categories/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"FERRAMENTAS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("FERRAMENTAS"));
    }

    @Test
    void rejectsUpdateToNameOfAnotherCategory() throws Exception {
        createCategory("Elétrica").andExpect(status().isCreated());
        long id = createAndGetId("Hidráulica");

        mvc.perform(put("/api/categories/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"elétrica\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void returnsNotFoundForUnknownCategory() throws Exception {
        mvc.perform(get("/api/categories/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Categoria não encontrada."));
    }

    @Test
    void deletesCategoryWithoutProducts() throws Exception {
        long id = createAndGetId("Temporária");

        mvc.perform(delete("/api/categories/" + id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/categories/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void refusesToDeleteCategoryWithProducts() throws Exception {
        long id = createAndGetId("Com produtos");
        jdbc.update("""
                INSERT INTO product (name, sku, category_id, quantity, min_stock, cost_price_cents,
                                     sale_price_cents, active, created_at, updated_at)
                VALUES ('Item', 'SKU-1', ?, 0, 0, 100, 200, 1, '2025-01-01 00:00:00.000', '2025-01-01 00:00:00.000')
                """, id);

        mvc.perform(delete("/api/categories/" + id))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(
                        "Não é possível excluir a categoria 'Com produtos': ela possui 1 produto(s) associado(s)."));
        mvc.perform(get("/api/categories/" + id)).andExpect(status().isOk());
    }

    @Test
    void unknownRouteUsesStandardErrorFormat() throws Exception {
        mvc.perform(get("/api/inexistente"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Recurso não encontrado."));
    }

    private ResultActions createCategory(String name) throws Exception {
        return mvc.perform(post("/api/categories").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\"}"));
    }

    private long createAndGetId(String name) throws Exception {
        createCategory(name).andExpect(status().isCreated());
        return jdbc.queryForObject("SELECT id FROM category WHERE name = ?", Long.class, name);
    }
}
