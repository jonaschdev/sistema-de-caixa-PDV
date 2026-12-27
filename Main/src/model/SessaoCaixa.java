package model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class SessaoCaixa {

    private int id;
    private int usuarioAberturaId;
    private Integer usuarioFechamentoId;
    private LocalDateTime abertoEm;
    private LocalDateTime fechadoEm;
    private BigDecimal valorAbertura;
    private BigDecimal valorFechamento;
    private BigDecimal diferenca;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getUsuarioAberturaId() { return usuarioAberturaId; }
    public void setUsuarioAberturaId(int v) { this.usuarioAberturaId = v; }
    public Integer getUsuarioFechamentoId() { return usuarioFechamentoId; }
    public void setUsuarioFechamentoId(Integer v) { this.usuarioFechamentoId = v; }
    public LocalDateTime getAbertoEm() { return abertoEm; }
    public void setAbertoEm(LocalDateTime v) { this.abertoEm = v; }
    public LocalDateTime getFechadoEm() { return fechadoEm; }
    public void setFechadoEm(LocalDateTime v) { this.fechadoEm = v; }
    public BigDecimal getValorAbertura() { return valorAbertura; }
    public void setValorAbertura(BigDecimal v) { this.valorAbertura = v; }
    public BigDecimal getValorFechamento() { return valorFechamento; }
    public void setValorFechamento(BigDecimal v) { this.valorFechamento = v; }
    public BigDecimal getDiferenca() { return diferenca; }
    public void setDiferenca(BigDecimal v) { this.diferenca = v; }

    public boolean isAberta() {
        return fechadoEm == null;
    }
}
