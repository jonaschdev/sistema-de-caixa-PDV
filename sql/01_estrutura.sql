-- Sistema de Caixa (PDV de bairro) - estrutura do banco sistema_caixa
-- Rode no Query Tool do pgAdmin, dentro do banco sistema_caixa.
-- Cuidado: apaga as tabelas antigas e tudo que está nelas.

DROP TABLE IF EXISTS itens_venda, pagamentos, vendas, produtos, sessoes_caixa, usuarios CASCADE;
DROP TABLE IF EXISTS movimentacoes CASCADE;

-- Atendentes. A senha guarda o hash (BCrypt), nunca o texto da senha.
CREATE TABLE usuarios (
    id     SERIAL PRIMARY KEY,
    nome   VARCHAR(100) NOT NULL,
    login  VARCHAR(50)  NOT NULL UNIQUE,
    senha  VARCHAR(100) NOT NULL,
    ativo  BOOLEAN      NOT NULL DEFAULT TRUE
);

-- Turno de caixa: quem abriu, quando, com quanto de troco, e o fechamento.
CREATE TABLE sessoes_caixa (
    id                     SERIAL PRIMARY KEY,
    usuario_abertura_id    INTEGER        NOT NULL REFERENCES usuarios (id),
    usuario_fechamento_id  INTEGER        REFERENCES usuarios (id),
    aberto_em              TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fechado_em             TIMESTAMP,
    valor_abertura         NUMERIC(12, 2) NOT NULL CHECK (valor_abertura >= 0),
    valor_fechamento       NUMERIC(12, 2) CHECK (valor_fechamento >= 0),
    diferenca              NUMERIC(12, 2),
    CHECK (fechado_em IS NULL OR fechado_em >= aberto_em)
);

-- Só pode existir um caixa aberto por vez.
CREATE UNIQUE INDEX ux_caixa_aberto ON sessoes_caixa ((1)) WHERE fechado_em IS NULL;

-- Produtos: nasce vazia, o cadastro vem depois.
-- codigo_barras: EAN do produto. codigo_balanca: código curto (4-5 dígitos) dos itens de balança.
CREATE TABLE produtos (
    id              SERIAL PRIMARY KEY,
    nome            VARCHAR(150)   NOT NULL,
    codigo_barras   VARCHAR(14)    UNIQUE,
    codigo_balanca  VARCHAR(6)     UNIQUE,
    preco           NUMERIC(10, 2) CHECK (preco >= 0),
    por_peso        BOOLEAN        NOT NULL DEFAULT FALSE,
    ativo           BOOLEAN        NOT NULL DEFAULT TRUE,
    CHECK (codigo_barras IS NOT NULL OR codigo_balanca IS NOT NULL),
    CHECK (por_peso OR preco IS NOT NULL)
);

-- Uma venda = uma compra inteira do cliente, ligada ao turno e à atendente.
CREATE TABLE vendas (
    id            SERIAL PRIMARY KEY,
    sessao_id     INTEGER        NOT NULL REFERENCES sessoes_caixa (id),
    usuario_id    INTEGER        NOT NULL REFERENCES usuarios (id),
    aberta_em     TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    finalizada_em TIMESTAMP,
    status        VARCHAR(12)    NOT NULL DEFAULT 'ABERTA' CHECK (status IN ('ABERTA', 'FINALIZADA', 'CANCELADA')),
    total         NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (total >= 0),
    troco         NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (troco >= 0)
);

-- Itens: guardam nome e preço da hora da venda, para o histórico não mudar se o preço mudar.
CREATE TABLE itens_venda (
    id              SERIAL PRIMARY KEY,
    venda_id        INTEGER        NOT NULL REFERENCES vendas (id),
    produto_id      INTEGER        NOT NULL REFERENCES produtos (id),
    nome_produto    VARCHAR(150)   NOT NULL,
    quantidade      INTEGER        NOT NULL CHECK (quantidade > 0),
    preco_unitario  NUMERIC(10, 2) NOT NULL CHECK (preco_unitario >= 0),
    subtotal        NUMERIC(12, 2) NOT NULL CHECK (subtotal >= 0)
);

-- Formas de pagamento da venda. Pode ter mais de uma (parte Pix, parte dinheiro).
CREATE TABLE pagamentos (
    id               SERIAL PRIMARY KEY,
    venda_id         INTEGER        NOT NULL REFERENCES vendas (id),
    forma_pagamento  VARCHAR(20)    NOT NULL CHECK (forma_pagamento IN ('PIX', 'CREDITO', 'DEBITO', 'DINHEIRO')),
    valor            NUMERIC(12, 2) NOT NULL CHECK (valor > 0)
);

CREATE INDEX ix_vendas_sessao ON vendas (sessao_id);
CREATE INDEX ix_itens_venda ON itens_venda (venda_id);
CREATE INDEX ix_pagamentos_venda ON pagamentos (venda_id);
