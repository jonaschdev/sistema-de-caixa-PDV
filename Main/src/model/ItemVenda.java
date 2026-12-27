package model;

import java.math.BigDecimal;

public class ItemVenda {

    private int id;
    private int vendaId;
    private int produtoId;
    private String nomeProduto;
    private int quantidade;
    private BigDecimal precoUnitario;
    private BigDecimal subtotal;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getVendaId() { return vendaId; }
    public void setVendaId(int v) { this.vendaId = v; }
    public int getProdutoId() { return produtoId; }
    public void setProdutoId(int v) { this.produtoId = v; }
    public String getNomeProduto() { return nomeProduto; }
    public void setNomeProduto(String v) { this.nomeProduto = v; }
    public int getQuantidade() { return quantidade; }
    public void setQuantidade(int v) { this.quantidade = v; }
    public BigDecimal getPrecoUnitario() { return precoUnitario; }
    public void setPrecoUnitario(BigDecimal v) { this.precoUnitario = v; }
    public BigDecimal getSubtotal() { return subtotal; }
    public void setSubtotal(BigDecimal v) { this.subtotal = v; }
}
