# Progresso

Última atualização: 2026-11-25 (etapa 3 concluída, 51 testes)

## Etapa 1: Fundação

### Validado

- [x] `mvn verify`: BUILD SUCCESS, 2 testes passando (`StatusControllerTest`).
      O `pom.xml` (starters do Spring Boot 4.0.6) estava correto, sem ajustes.
- [x] Docker Desktop (WSL2) instalado: Docker 29.9.2.
- [x] `docker compose up --build`: banco (Postgres 17) saudável e aplicação no ar.
- [x] Flyway: migração `V1__criar_tabela_ativo.sql` validada e aplicada (schema na versão 1).
- [x] <http://localhost:8080/api/status> responde `{"situacao":"no ar", ...}`.
- [x] <http://localhost:8080/actuator/health> responde `{"status":"UP"}`.

### Ainda não validado

- [ ] CI no GitHub Actions (`.github/workflows/ci.yml`): só roda depois do push;
      o workflow ainda não foi executado.
- [x] Badge do README apontando para `arturleandrogon-algo50/carteira-clara`
      (só vai mostrar o status depois que o repositório existir no GitHub com esse
      nome e o CI rodar).
- [ ] Rodar com Java 21 (a máquina local usa JDK 25; o container e o CI definem
      a versão real).
- [ ] Maven no `Path` do Windows (adicionar `C:\Users\User\tools\apache-maven-3.9.16\bin`
      pela interface; a gravação automática foi bloqueada).

## Notas do ambiente (só nesta máquina, não vão para o repositório)

- Rede/antivírus intercepta HTTPS e o Java não confiava no certificado. Solução:
  variável de usuário `MAVEN_OPTS=-Djavax.net.ssl.trustStoreType=WINDOWS-ROOT`.
- Maven 3.9.16 instalado manualmente em `C:\Users\User\tools\apache-maven-3.9.16`
  (não existe pacote do Maven no winget).
- Se o mesmo erro de certificado aparecer em outras ferramentas, a causa é a mesma.

## Etapa 2: Domínio (concluída)

Java puro, sem Spring, com testes unitários.

### Pronto

- [x] `Dinheiro` (`domain/Dinheiro.java`) com 10 testes (`DinheiroTest`).
- [x] `TipoAtivo` (`domain/TipoAtivo.java`) e `Ativo` (`domain/Ativo.java`), com BTC
      e ETH, com 5 testes (`AtivoTest`).
- [x] `Posicao` (`domain/Posicao.java`) com lucro, prejuízo e variação percentual,
      com 12 testes (`PosicaoTest`).
- [x] `mvn test`: BUILD SUCCESS, **29 testes passando** (2 API + 5 `Ativo` +
      10 `Dinheiro` + 12 `Posicao`).


## Etapa 3: Persistência e API de posições (concluída)

### Pronto

- [x] Migração `V2__criar_tabela_posicao.sql` validada no Postgres (Flyway na
      versão 2).
- [x] Porta `PosicaoRepositorio` no domínio (`domain/PosicaoRepositorio.java`).
- [x] Entidades `AtivoEntidade` e `PosicaoEntidade` e repositórios
      `AtivoJpaRepository` e `PosicaoJpaRepository` em `infra/persistencia`.
- [x] Adaptador `PosicaoRepositorioJpa` (implementa `PosicaoRepositorio`) com
      5 testes (`PosicaoRepositorioJpaTest`, usando Mockito).
- [x] Catálogo de ativos no domínio (`Ativo.doCatalogo`), com 7 testes em `AtivoTest`.
- [x] Caso de uso `RegistrarPosicao` com 3 testes.
- [x] Caso de uso `ConsultarCarteira` (custo, valor atual, lucro e variação; ativo
      sem preço fica fora do valor de mercado do total) com 5 testes.
- [x] API REST em `PosicaoController`, com 5 testes:
  - `POST /api/posicoes` registra uma posição (símbolo, quantidade, preço médio).
  - `GET /api/posicoes` consulta a carteira; o preço atual vai na URL
    (ex.: `?BTC=350000&ETH=18000`).
  - Erros 400 com mensagens claras (`TratadorDeErros`).
- [x] Teste de integração com PostgreSQL real (Testcontainers), com 2 testes
      (`PosicaoApiIntegracaoTest`): sobe a aplicação inteira, faz um `POST` e um
      `GET` reais pelo HTTP e confere o erro 400 de ativo fora do catálogo.
- [x] `mvn test`: BUILD SUCCESS, **51 testes passando** (2 integração + 2 `Status`
      + 5 `PosicaoController` + 5 `ConsultarCarteira` + 3 `RegistrarPosicao`
      + 7 `Ativo` + 10 `Dinheiro` + 12 `Posicao` + 5 adaptador).

### Decisões tomadas

- [x] Preço atual: **informado na consulta** (parâmetros na URL do `GET`). A
      CoinGecko entra na etapa 4.
- [x] Teste com banco real: **automático, com Testcontainers**, no lugar do teste
      manual com `docker compose`. Ele roda junto com o `mvn test`.

### Atenção

- O `mvn test` agora **precisa do Docker Desktop aberto** (o Testcontainers sobe um
  PostgreSQL 17 temporário para o teste de integração).

## Cronograma (roadmap do README)

| Etapa | Situação |
|---|---|
| 1. Fundação | concluída |
| 2. Domínio | concluída |
| 3. Persistência e API de posições | concluída |
| 4. Preços reais (CoinGecko) | não iniciada |
| 5. Histórico de cotações | não iniciada |
| 6. Análise com IA | não iniciada |
| 7. Registro de decisões e fundamentos | não iniciada |
| 8. Tela, Swagger, demo, Codespaces | não iniciada |

## Próximo passo

Começar a etapa 4: preços reais da CoinGecko, com cache e tratamento de limite.