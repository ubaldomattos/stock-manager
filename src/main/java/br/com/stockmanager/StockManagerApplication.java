package br.com.stockmanager;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class StockManagerApplication {

    public static void main(String[] args) {
        ensureDataDirectory();
        SpringApplication.run(StockManagerApplication.class, args);
    }

    /** O SQLite cria o arquivo do banco, mas não a pasta que o contém. */
    private static void ensureDataDirectory() {
        try {
            Files.createDirectories(Path.of("data"));
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível criar a pasta 'data'", e);
        }
    }
}
