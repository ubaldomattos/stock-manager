package br.com.stockmanager;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class StockManagerApplicationTests {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void contextLoadsAndMigrationCreatesTables() {
        List<String> tables = jdbc.queryForList(
                "SELECT name FROM sqlite_master WHERE type = 'table'", String.class);

        assertThat(tables).contains("category", "product", "stock_movement");
    }

    @Test
    void foreignKeysAreEnforced() {
        Integer enabled = jdbc.queryForObject("PRAGMA foreign_keys", Integer.class);

        assertThat(enabled).isEqualTo(1);
    }
}
