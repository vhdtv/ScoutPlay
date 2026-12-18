# Plano de melhorias — 2026-12-18

Base: `ScoutPlay2.0` @ e72ff0d. Auditoria: `auditoria-2026-12-18-v2.md`.
Ao iniciar a T1, o dev versiona este arquivo em `docs/tech-lead/plano.md`.

## Decisões do Victor
- D1: Branch principal → `ScoutPlay2.0` vira a padrão; `main` vira a tag `v1-legado`.
- D2: Branches → mergear `agent/hardening-validacao` e `historico` na 2.0; criar tag e apagar `feat/db-remodel`, `Maria-Clara-Br`, `video`, `frontpv` (e `main` após a tag).
- D3: Vínculo responsável ↔ menor → convite que o atleta precisa aceitar.
- D4: IA → Ollama local por padrão; Anthropic só se ativada por config, sem enviar nome de menores.
- D5: Fotos em `back-end/uploads/` → tirar do índice, sem reescrever o histórico.

## Tarefas (em ordem de execução)

### T1 — Atualizar CLAUDE.md do dev para a 2.0  [alta] [P]  ✅ concluída (revisão 1, 2026-12-18)
- Problema: CLAUDE.md descreve a `main` (Java 21, pacote `repositorys`, Atleta/Olheiro/Responsavel, HTML estático, auth por header).
- O que fazer: refletir `back-end/` + `front-end/`, Java 17, `repositories/`, modelo `Usuario` + `TipoConta` + `DetalhePerfil`, auth por cookie `access_token`, comandos de teste do front (`npm run check`, `npm test`).
- Critério de aceite: todo comando e caminho citado existe na 2.0.

### T2 — Integrar hardening e historico na 2.0  [alta] [P]  (D2)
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

### T7b — Responsável cancela convite e desfaz vínculo  [média] [P]  (D3)
- Problema: após a T7 não há rota para o responsável retirar um convite pendente nem para encerrar o vínculo depois do aceite (o antigo `desvincularResponsavel` do `UsuarioService` não tem rota).
- O que fazer: no `ResponsavelService`, o responsável logado cancela o próprio convite pendente para um atleta e desfaz o vínculo com um atleta que ele representa. Só o responsável vinculado pode desfazer (o atleta menor não remove o responsável sozinho, para não burlar a supervisão). Remover o método antigo sem rota. Front: botões em Configurações/perfil do atleta para o responsável.
- Critério de aceite: testes — cancelar remove o convite da lista do atleta; cancelar convite inexistente ou de outro responsável → 404; desfazer pelo responsável vinculado deixa `possuiResponsavel=false` e permite novo convite; outro responsável ou o próprio atleta tentando desfazer → 403/404; `bash ./mvnw test` e `npm run check && npm test && npm run build` passam.

### T8 — PATCH de perfil: DTO, validação e foto  [média] [P]
- Problema: `PATCH /api/user` devolve entidade `DetalhePerfil` e dá NPE sem detalhes; `PATCH /api/user/info` aceita `fotoPerfil` arbitrário.
- O que fazer: resposta em DTO; criar detalhe se ausente; `fotoPerfil` só via upload.
- Critério de aceite: testes para usuário sem detalhes (200) e `fotoPerfil` externo rejeitado (400).

### T9 — Exclusão de conta (RF10)  [média] [M]
- Problema: `UsuarioService.deletar()` e similares vazios; não há endpoint.
- O que fazer: `DELETE /api/user` (próprio usuário) removendo/anonimizando dados pessoais, posts, mídias e vínculos; remover métodos stub não usados.
- Critério de aceite: teste — após exclusão, login falha e `GET /api/user?user=<username>` retorna 404.

### T10 — IA: provedor configurável e proteção de menores  [média] [M]  (D4)
- Problema: Anthropic é usada sempre que há chave e recebe nome/idade de menores; modelo fixo no código.
- O que fazer: `app.ia.provider=ollama|anthropic` (padrão ollama); modelo por propriedade; no contexto enviado à Anthropic, menores sem nome (identificador anônimo).
- Critério de aceite: teste unitário do `AIContextService` — com provider anthropic, nenhum nome de atleta < 18 aparece no contexto.

### T11 — Mover IA para fora do jar  [média] [P]
- Problema: 36 MB em `back-end/src/main/resources/ia` empacotados no jar; `app.py` com caminho `C:\Users\Lucas\...`.
- O que fazer: mover para `ia/` na raiz com README; apagar `app.py`; CSVs e notebooks em `ia/pesquisa/`.
- Critério de aceite: `uvicorn api:app` sobe a partir de `ia/`; jar gerado sem pasta `ia`.

### T12 — Limpeza de arquivos mortos  [média] [P]  ✅ concluída (revisão 1, 2026-12-18)
- O que fazer: remover `back-end/src/main/resources/static/` (front HTML legado), testes `*.java.old`, `front-end/verify-integration.cjs`, `front-end/src/api/MockAPI.ts`, args de exemplo do `.vscode/launch.json`; dar bit de execução ao `mvnw`.
- Critério de aceite: build e testes de back e front passam; `git ls-files -s back-end/mvnw` mostra 100755.

### T13 — Dependências do front fixas  [média] [P]
- Problema: várias dependências `latest` e pacotes não usados (`@tanstack/ai-openai`, `-gemini`...).
- O que fazer: fixar versões do lockfile atual; remover o que não é importado.
- Critério de aceite: `npm ci && npm run check && npm test && npm run build` passam.

### T14 — Testes de autorização e login  [média] [M]
- Problema: `LoginControllerTest` todo comentado; sem testes de permissão.
- O que fazer: reescrever teste de login; cobrir avaliar (só olheiro), shortlist, posts de outro usuário, vínculo.
- Critério de aceite: testes novos passam; cobertura back-end ≥ 50%.

### T15 — Docs alinhados à 2.0  [baixa] [P]
- Problema: `guia-integracao-frontend.html/.pdf` e Postman citam rotas antigas.
- O que fazer: atualizar guia e coleção Postman para as rotas atuais (ou apagar o PDF e manter só o HTML/Markdown).
- Critério de aceite: nenhuma rota citada em `docs/` inexistente no código.

## Fora do escopo
- Reescrever histórico git (D5).
- Migração de banco/`ddl-auto` em prod.
- Novas funcionalidades além das listadas.
