# Sistema de Caixa (back-end em Java)

## Como rodar
1. No pgAdmin, no banco `sistema_caixa`, execute `sql/01_estrutura.sql` (apaga as tabelas antigas).
2. Abra esta pasta na IDE, marque `Main/src` como pasta de código-fonte e adicione o driver do PostgreSQL (o .jar).
3. Execute `CaixaApp`. No primeiro acesso ele pede o cadastro do primeiro atendente.

Requer Java 17 ou mais novo. A senha do banco padrão é a do seu ambiente local; para mudar,
defina `CAIXA_DB_PASS`. Antes de publicar no GitHub, tire a senha de `ConexaoFactory.java`.

## Etiqueta da balança (confira na sua!)
`2` + 5 dígitos do produto + 6 dígitos do valor em centavos + 1 dígito verificador.
Balanças podem ser configuradas de outro jeito; ajuste as constantes em `service/LeitorCodigo.java`.
