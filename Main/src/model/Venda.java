package model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Venda {

    public enum Status { ABERTA, FINALIZADA, CANCELADA }

    private int id;
    private int sessaoId;
    private int usuarioId;
    private LocalDateTime abertaEm;
    private LocalDateTime finalizadaEm;
    private Status status;
    private BigDecimal total = BigDecimal.ZERO;
    private BigDecimal troco = BigDecimal.ZERO;

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getSessaoId() { return sessaoId; }
    public void setSessaoId(int v) { this.sessaoId = v; }
    public int getUsuarioId() { return usuarioId; }
    public void setUsuarioId(int v) { this.usuarioId = v; }
    public LocalDateTime getAbertaEm() { return abertaEm; }
    public void setAbertaEm(LocalDateTime v) { this.abertaEm = v; }
    public LocalDateTime getFinalizadaEm() { return finalizadaEm; }
    public void setFinalizadaEm(LocalDateTime v) { this.finalizadaEm = v; }
    public Status getStatus() { return status; }
    public void setStatus(Status v) { this.status = v; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal v) { this.total = v; }
    public BigDecimal getTroco() { return troco; }
    public void setTroco(BigDecimal v) { this.troco = v; }
}
