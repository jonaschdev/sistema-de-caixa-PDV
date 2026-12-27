package model;

public enum FormaPagamento {
    PIX("Pix"),
    CREDITO("Crédito"),
    DEBITO("Débito"),
    DINHEIRO("Dinheiro");

    private final String descricao;

    FormaPagamento(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }
}
