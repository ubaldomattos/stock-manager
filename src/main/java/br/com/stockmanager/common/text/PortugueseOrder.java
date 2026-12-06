package br.com.stockmanager.common.text;

import java.text.Collator;
import java.util.Comparator;
import java.util.Locale;
import java.util.function.Function;

/**
 * Ordem alfabética do português, para listagens exibidas ao usuário.
 * O SQLite ordena por código de caractere, o que colocaria "Água" depois de "Zebra".
 */
public final class PortugueseOrder {

    private static final Collator COLLATOR = Collator.getInstance(Locale.of("pt", "BR"));

    /** Compara textos ignorando caixa e tratando letras acentuadas junto das sem acento. */
    public static final Comparator<String> TEXT = COLLATOR::compare;

    private PortugueseOrder() {
    }

    public static <T> Comparator<T> by(Function<T, String> key) {
        return Comparator.comparing(key, TEXT);
    }
}
