package br.com.stockmanager.movement;

public enum MovementType {
    /** Entrada: aumenta o saldo. */
    IN("Entrada"),
    /** Saída: reduz o saldo. */
    OUT("Saída");

    private final String label;

    MovementType(String label) {
        this.label = label;
    }

    /** Nome em português, para relatórios. */
    public String label() {
        return label;
    }
}
