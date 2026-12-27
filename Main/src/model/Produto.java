package model;

import java.math.BigDecimal;

public class Produto {

    private int id;
    private String nome;
    private String codigoBarras;
    private String codigoBalanca;
    private BigDecimal preco;
    private boolean porPeso;
    private boolean ativo;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getCodigoBarras() { return codigoBarras; }
    public void setCodigoBarras(String v) { this.codigoBarras = v; }
    public String getCodigoBalanca() { return codigoBalanca; }
    public void setCodigoBalanca(String v) { this.codigoBalanca = v; }
    public BigDecimal getPreco() { return preco; }
    public void setPreco(BigDecimal preco) { this.preco = preco; }
    public boolean isPorPeso() { return porPeso; }
    public void setPorPeso(boolean porPeso) { this.porPeso = porPeso; }
    public boolean isAtivo() { return ativo; }
    public void setAtivo(boolean ativo) { this.ativo = ativo; }
}
