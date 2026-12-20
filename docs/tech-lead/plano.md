# Plano de melhorias — 2026-12-18

Base: `ScoutPlay2.0` @ e72ff0d. Auditoria: `auditoria-2026-12-18-v2.md`.
Ao iniciar a T1, o dev versiona este arquivo em `docs/tech-lead/plano.md`.

## Decisões do Victor
- D1: Branch principal → `ScoutPlay2.0` vira a padrão; `main` vira a tag `v1-legado`.
- D2: Branches → mergear `agent/hardening-validacao` e `historico` na 2.0; criar tag e apagar `feat/db-remodel`, `Maria-Clara-Br`, `video`, `frontpv` (e `main` após a tag).
- D3: Vínculo responsável ↔ menor → convite que o atleta precisa aceitar.
- D4: IA → Ollama local por padrão; Anthropic só se ativada por config, sem enviar nome de menores.
- D5: Fotos em `back-end/uploads/` → tirar do índice, sem reescrever o histórico.
- D6: Repetição de avaliação → uma avaliação por olheiro por atleta; avaliar de novo atualiza a anterior (2026-12-18).
- D7: Responsável encontra o atleta → busca de atletas liberada ao responsável, com botão de convite no resultado (2026-12-18).

## Tarefas (em ordem de execução)

### T1 — Atualizar CLAUDE.md do dev para a 2.0  [alta] [P]  ✅ concluída (revisão 1, 2026-12-18)
- Problema: CLAUDE.md descreve a `main` (Java 21, pacote `repositorys`, Atleta/Olheiro/Responsavel, HTML estático, auth por header).
- O que fazer: refletir `back-end/` + `front-end/`, Java 17, `repositories/`, modelo `Usuario` + `TipoConta` + `DetalhePerfil`, auth por cookie `access_token`, comandos de teste do front (`npm run check`, `npm test`).
- Critério de aceite: todo comando e caminho citado existe na 2.0.

### T2 — Integrar hardening e historico na 2.0  [alta] [P]  (D2)  ✅ concluída (revisão 1, com ressalvas resolvidas, 2026-12-18)
- O que fazer: merge de `agent/hardening-validacao` e `historico` em `ScoutPlay2.0`, resolver conflitos.
- Critério de aceite: `./mvnw test` passa com os cenários Cucumber incluídos (CucumberTest); `npm run check && npm test && npm run build` passam; CI verde.

### T3 — Reorganizar branches  [alta] [P]  (D1, D2)  ✅ concluída (revisão 1, 2026-12-18)
- O que fazer: tag `v1-legado` em `main`; tags `arquivo/<nome>` nas 4 branches obsoletas; `ScoutPlay2.0` como default no GitHub; apagar as branches obsoletas. Executado só com ok explícito do Victor no momento.
- Critério de aceite: `git ls-remote --tags` mostra as tags; branch default = ScoutPlay2.0; CI aponta para a nova default.

### T4 — Tirar fotos do índice  [alta] [P]  (D5) ✅ concluída (revisão 1, 2026-12-18)
- Problema: 12 fotos em `back-end/uploads/fotos_perfil/` versionadas apesar do `.gitignore`.
- O que fazer: `git rm --cached` nas fotos, manter `uploads/media/.gitkeep`.
- Critério de aceite: `git ls-files back-end/uploads` lista só `.gitkeep`; app sobe e seed funciona sem as fotos.

### T5 — Whitelist de detalhes de perfil e projeção pública  [alta] [M]  ✅ concluída (revisão 1, 2026-12-18)
- Problema: `POST /api/profile-detail` e `PATCH /api/user` aceitam qualquer chave (atleta grava `RESPONSAVEL`); `GET /api/user` público devolve `detalhesPerfil` inteiro (CEP).
- O que fazer: lista fechada de chaves editáveis pelo usuário; chaves de sistema (`RESPONSAVEL*`) só pelo service; resposta pública sem CEP/telefone/CPF.
- Critério de aceite: teste que tenta gravar `RESPONSAVEL` via API recebe 400; `GET /api/user` sem login não contém `cep`.

### T6 — Autenticação via SecurityContext nos controllers  [alta] [M]  ✅ concluída (revisão 1, 2026-12-18)
- Problema: controllers leem `@CookieValue("access_token")`; com `Authorization: Bearer` retornam 400.
- O que fazer: usar `SecurityUtils.currentUserId()` em todos os endpoints autenticados.
- Critério de aceite: teste funcional chamando um endpoint autenticado com Bearer e outro com cookie, ambos 200.

### T7 — Vínculo responsável por convite  [alta] [M]  (D3)  ✅ concluída (revisão 1, 2026-12-18)
- Problema: `POST /api/user/{username}/responsavel` vincula qualquer menor sem confirmação.
- O que fazer: responsável cria convite pendente; atleta menor aceita ou recusa; só após aceite vale o vínculo. Front com tela de aceite.
- Critério de aceite: testes — convite fica pendente; outro atleta não aceita convite alheio; após aceite `possuiResponsavel=true`; recusa não vincula.

### T7b — Responsável cancela convite e desfaz vínculo  [média] [P]  (D3)  ✅ concluída (revisão 1, 2026-12-18)
- Problema: após a T7 não há rota para o responsável retirar um convite pendente nem para encerrar o vínculo depois do aceite (o antigo `desvincularResponsavel` do `UsuarioService` não tem rota).
- O que fazer: no `ResponsavelService`, o responsável logado cancela o próprio convite pendente para um atleta e desfaz o vínculo com um atleta que ele representa. Só o responsável vinculado pode desfazer (o atleta menor não remove o responsável sozinho, para não burlar a supervisão). Remover o método antigo sem rota. Front: botões em Configurações/perfil do atleta para o responsável.
- Critério de aceite: testes — cancelar remove o convite da lista do atleta; cancelar convite inexistente ou de outro responsável → 404; desfazer pelo responsável vinculado deixa `possuiResponsavel=false` e permite novo convite; outro responsável ou o próprio atleta tentando desfazer → 403/404; `bash ./mvnw test` e `npm run check && npm test && npm run build` passam.

### T8 — PATCH de perfil: DTO, validação e foto  [média] [P]  ✅ concluída (revisão 2, 2026-12-18)
- Problema: `PATCH /api/user` devolve entidade `DetalhePerfil` e dá NPE sem detalhes; `PATCH /api/user/info` aceita `fotoPerfil` arbitrário.
- O que fazer: resposta em DTO; criar detalhe se ausente; `fotoPerfil` só via upload.
- Critério de aceite: testes para usuário sem detalhes (200) e `fotoPerfil` externo rejeitado (400).

### T9 — Exclusão de conta (RF10)  [média] [M]  ✅ concluída (revisão 1, 2026-12-18)
- Problema: `UsuarioService.deletar()` e similares vazios; não há endpoint.
- O que fazer: `DELETE /api/user` (próprio usuário) removendo/anonimizando dados pessoais, posts, mídias e vínculos; remover métodos stub não usados.
- Critério de aceite: teste — após exclusão, login falha e `GET /api/user?user=<username>` retorna 404.

### T10 — IA: provedor configurável e proteção de menores  [média] [M]  (D4)  ✅ concluída (revisão 1, 2026-12-18)
- Problema: Anthropic é usada sempre que há chave e recebe nome/idade de menores; modelo fixo no código.
- O que fazer: `app.ia.provider=ollama|anthropic` (padrão ollama); modelo por propriedade; no contexto enviado à Anthropic, menores sem nome (identificador anônimo).
- Critério de aceite: teste unitário do `AIContextService` — com provider anthropic, nenhum nome de atleta < 18 aparece no contexto.

### T11 — Mover IA para fora do jar  [média] [P]  ✅ concluída (revisão 1, 2026-12-18)
- Problema: 36 MB em `back-end/src/main/resources/ia` empacotados no jar; `app.py` com caminho `C:\Users\Lucas\...`.
- O que fazer: mover para `ia/` na raiz com README; apagar `app.py`; CSVs e notebooks em `ia/pesquisa/`.
- Critério de aceite: `uvicorn api:app` sobe a partir de `ia/`; jar gerado sem pasta `ia`.

### T12 — Limpeza de arquivos mortos  [média] [P]  ✅ concluída (revisão 1, 2026-12-18)
- O que fazer: remover `back-end/src/main/resources/static/` (front HTML legado), testes `*.java.old`, `front-end/verify-integration.cjs`, `front-end/src/api/MockAPI.ts`, args de exemplo do `.vscode/launch.json`; dar bit de execução ao `mvnw`.
- Critério de aceite: build e testes de back e front passam; `git ls-files -s back-end/mvnw` mostra 100755.

### T13 — Dependências do front fixas  [média] [P]  ✅ concluída (revisão 1, 2026-12-18)
- Problema: várias dependências `latest` e pacotes não usados (`@tanstack/ai-openai`, `-gemini`...).
- O que fazer: fixar versões do lockfile atual; remover o que não é importado.
- Critério de aceite: `npm ci && npm run check && npm test && npm run build` passam.

### T14 — Testes de autorização e login  [média] [M]  ✅ concluída (revisão 1, 2026-12-18)
- Problema: `LoginControllerTest` todo comentado; sem testes de permissão.
- O que fazer: reescrever teste de login; cobrir avaliar (só olheiro), shortlist, posts de outro usuário, vínculo.
- Critério de aceite: testes novos passam; cobertura back-end ≥ 50%.

### T14b — Login inválido retorna 401 (RF04)  [média] [P]  ✅ concluída (revisão 1, 2026-12-18)
- Problema: `docs/requisitos/requisitos-funcionais.md:50` exige 401 para credenciais inválidas; `AuthService` lança `IllegalArgumentException` → 400. Achado na revisão da T14 (testes fixaram o 400).
- O que fazer: credenciais inválidas → 401 `UNAUTHORIZED` com a mesma mensagem genérica; front de login continua exibindo a `message`.
- Critério de aceite: `LoginControllerTest` e `AutorizacaoFunctionalTest` esperam 401 para senha errada e e-mail inexistente; validação de campos continua 400; front check/test/build ok.

### T15 — Docs alinhados à 2.0  [baixa] [P]  ✅ concluída (revisão 1, 2026-12-18)
- Problema: `guia-integracao-frontend.html/.pdf` e Postman citam rotas antigas.
- O que fazer: atualizar guia e coleção Postman para as rotas atuais (ou apagar o PDF e manter só o HTML/Markdown).
- Critério de aceite: nenhuma rota citada em `docs/` inexistente no código.

## Rodada 2 — correções do teste E2E (2026-12-18)
Origem: relatório do teste como usuário (pilha 127–141, screenshots em `teste-e2e/shots/`). Base: `ScoutPlay2.0`. Aprovada pelo Victor em 18:38.

### T16 — Sessão sobrevive a F5 e URL direta  [alta] [M] ✅
- Problema: a checagem de rota protegida roda no SSR do TanStack Start, onde não há `localStorage`; F5 ou abrir uma URL direto manda para /login mesmo com cookie válido (já existia na 2.0).
- O que fazer: guard de rota decide pela sessão real (`GET /api/session` com o cookie, no cliente ou repassando o cookie no SSR), sem depender de `localStorage` no servidor.
- Critério de aceite: logado, F5 em /feed, /settings e /user/<x> mantém a página; abrir essas URLs em aba nova mantém; sem sessão continua indo para /login. Teste (Vitest) do guard nos dois casos; check/test/build ok.

### T17 — Estado de "Minha lista" no perfil  [média] [P] ✅
- Problema: o botão no perfil do atleta não reflete se ele já está na shortlist do olheiro; ao reabrir aparece desmarcado.
- O que fazer: o perfil (ou endpoint da shortlist) informa ao olheiro logado se o atleta está na lista; o botão mostra Adicionar/Remover conforme o estado.
- Critério de aceite: teste funcional — após adicionar, `GET` do perfil (logado como o olheiro) indica que está na lista; o front exibe "Remover"; outro olheiro vê "Adicionar".

### T18 — Regras de avaliação e shortlist  [média] [M]  (D6) ✅
- Problema: o olheiro avalia outro olheiro, a si mesmo e o mesmo atleta várias vezes; a shortlist aceita olheiro.
- O que fazer: avaliar e adicionar à shortlist só para contas ATLETA, nunca a si mesmo; repetição segue a D6.
- Critério de aceite: testes — avaliar/shortlist de olheiro ou de si mesmo → 409 sem gravar; segunda avaliação do mesmo olheiro para o mesmo atleta atualiza nota/comentário (continua 1 registro); fluxo válido continua 200.

### T19 — Erros de validação e rota inexistente  [média] [P] ✅
- Problema: comentário de avaliação > 500 caracteres dá 500; rota ou método inexistente dá 500.
- O que fazer: limite de tamanho validado no DTO (400 `VALIDATION_ERROR`), coluna compatível; `GlobalExceptionHandler` trata `NoResourceFoundException`/`NoHandlerFoundException` → 404 e `HttpRequestMethodNotSupportedException` → 405, em `ApiResponse`.
- Critério de aceite: testes — comentário com 501 chars → 400; `GET /api/inexistente` → 404; `PUT /api/login` → 405; nenhum 500 nesses casos.

### T20 — Ajustes de UX do front  [baixa] [M] ✅
- Problema: data da avaliação crua (`2026-12-18T18:24:57…`); "Publicar" sem arquivo não avisa; cadastro termina sem mensagem de sucesso; chat da IA abre sozinho por cima do feed.
- O que fazer: data formatada pt-BR; validação com mensagem ao publicar sem arquivo; aviso de sucesso após cadastro; chat da IA começa fechado e só abre por clique.
- Critério de aceite: verificado no navegador com screenshot de cada item; check/test/build ok.

### T21 — Responsável encontra o atleta para convidar  [média] [M]  (D7) ✅
- Problema: o responsável não tem busca de atletas; só convida quem já conhece pela URL do perfil.
- O que fazer: liberar `GET /api/atletas` e a tela de busca para RESPONSAVEL; no resultado, botão "Convidar" para atleta menor (estado conforme `GET /api/user/{u}/responsavel`).
- Critério de aceite: responsável logado encontra um atleta menor na busca e envia convite sem digitar URL; atleta maior não mostra o botão; testes do back (permissão) e do front.

### T22 — Altura exibida na unidade certa  [baixa] [P] ✅
- Problema: o perfil mostra "1.82 cm" — o valor é gravado em metros e a tela acrescenta " cm" (`routes/user/$user.tsx`).
- O que fazer: definir uma unidade só (metros, como o cadastro grava) e exibir formatado em pt-BR ("1,82 m"); conferir cadastro, settings e busca de atletas para usar a mesma unidade.
- Critério de aceite: perfil de atleta com altura 1.82 mostra "1,82 m"; valor ausente não mostra o card; teste Vitest do formatador; check/test/build ok; screenshot do perfil.

## Rodada 3 — reauditoria da 2.0 em d582562 (2026-12-20)
Base: ScoutPlay2.0 d582562. `./mvnw verify` 97 testes, linhas 73,8%; front check 0 erros/63 warnings; `npm audit --omit=dev`: 6 críticas, 4 altas, 1 moderada. Victor deu permissão total (2026-12-20 00:04Z): push/PR/merge sem pedir ok.

- D8 (tech lead, sob permissão total): mudanças de schema seguem sem Flyway por ora — entidade ganha `@Column(length/unique)` (ambientes novos) e o mesmo ajuste vai num script SQL idempotente em `back-end/src/main/resources/db/ajustes/` documentado no README do back (ambientes existentes, porque `ddl-auto=update` não altera coluna existente). Flyway segue fora do escopo.

### T23 — Dependências do front com vulnerabilidade  [alta] [P]
- Problema: `npm audit --omit=dev` aponta 6 críticas (TanStack Start: XSS refletido em server functions, <1.170.1; vite <7.3.8) e altas (seroval, js-yaml, source-map-js, zod).
- O que fazer: subir `@tanstack/react-start` (e pacotes TanStack irmãos na mesma versão) para ≥1.170.1 e `vite` para ≥7.3.8, versões exatas; `npm audit fix` sem `--force` para as transitivas. Sincronizar `docs/tech-lead/plano.md` do repo com o plano canônico do tech lead.
- Critério de aceite: `npm audit --omit=dev` sem crítica/alta; check/test/build ok; app sobe e login + feed funcionam (screenshot).

### T24 — Tamanho de colunas compatível com a validação  [alta] [P]  (D8)
- Problema: `CommentDataInputDTO.texto` e `PostDataInputDTO.descricao` aceitam 1000 caracteres e `titulo` 120, mas `Comentario.texto`, `Post.descricao` e `Post.titulo` não têm `@Column(length)` → VARCHAR(255): comentário/descrição entre 256 e 1000 caracteres dá 500.
- O que fazer: `@Column(length = 1000)` em `Comentario.texto` e `Post.descricao`, `length = 120` em `Post.titulo`; script SQL idempotente (ALTER COLUMN ... TYPE varchar(n)) conforme D8; revisar as demais colunas String com `@Size` no DTO.
- Critério de aceite: testes — comentário com 1000 chars → 200 e 1001 → 400; post com descrição de 1000 → 200; nenhum 500.

### T25 — Upload acima do limite responde 413  [média] [P]
- Problema: arquivo > 10 MB lança `MaxUploadSizeExceededException`, sem handler → 500.
- O que fazer: handler em `GlobalExceptionHandler` → 413 `PAYLOAD_TOO_LARGE` em `ApiResponse`, mensagem com o limite; front mostra a mensagem no modal de post e no avatar.
- Critério de aceite: teste MockMvc com multipart > limite → 413 (pode reduzir o limite via propriedade no teste); front exibe a mensagem; check/test/build ok.

### T26 — Unicidade da avaliação no banco e convite na busca  [média] [M]  (D6, D7, D8)
- Problema (sugestões da rodada 2): upsert da avaliação sem constraint permite duplicata em corrida; busca do responsável faz 1 `GET /responsavel` por card; `@SuppressWarnings("unchecked")` fora do método com o cast (`UsuarioService.shortlistDe`).
- O que fazer: `@Table(uniqueConstraints = atleta+olheiro)` em `Avaliacao` + script D8 que remove duplicatas (mantém a mais recente) antes de criar o índice; upsert trata `DataIntegrityViolationException` relendo o registro; `AtletaCardDTO` ganha `situacaoConvite` (só quando o solicitante é RESPONSAVEL) e o front usa esse campo; mover o `@SuppressWarnings`.
- Critério de aceite: teste — duas avaliações do mesmo olheiro continuam 1 registro e o índice existe no schema de teste; busca como responsável traz `situacaoConvite` e como olheiro não traz; front sem requisição por card; testes back/front ok.

### T27 — Datas com fuso e ajustes de formulário  [baixa] [P]
- Problema (sugestões da rodada 2): datas saem como `LocalDateTime` sem fuso; textarea da avaliação sem `maxLength`; altura inválida em Configurações é descartada sem aviso e aparece com ponto.
- O que fazer: serializar datas da API com offset (ISO-8601, `OffsetDateTime` ou Jackson com zona configurada, sem mudar o nome dos campos); `maxLength={500}` com contador na avaliação; Configurações avisa altura inválida e mostra "1,82".
- Critério de aceite: teste do back confere offset no JSON de avaliação/post; Vitest do formatador com offset; check/test/build ok; screenshot do aviso.

### T28 — Código morto e warnings do front  [baixa] [P]
- Problema: `front-end/src/services/postService.tsx` (mock com TODO, não usado); `VideoService` sem uso (0% cobertura); 63 warnings do Biome (13 `noExplicitAny`, a11y, `noArrayIndexKey`).
- O que fazer: remover `postService.tsx` e `VideoService` (manter entidade/repositório `VideoAtleta`, referenciados por `Avaliacao`); zerar os warnings tipando os `any` e corrigindo a11y; deixar o Biome falhar com warning no `npm run check`.
- Critério de aceite: `npm run check` com 0 warnings e configurado para falhar em warning; back verify ok; nenhum comportamento muda (testes existentes passam).

## Fora do escopo
- Reescrever histórico git (D5).
- Flyway/migração versionada e troca de `ddl-auto` em prod (ajustes pontuais seguem a D8).
- Novas funcionalidades além das listadas.
