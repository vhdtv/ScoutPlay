# Guia de integração front-end ↔ back-end (ScoutPlay 2.0)

Referência das rotas da API para quem trabalha no `front-end/` ou testa pelo Postman
(`docs/ScoutPlay.postman_collection.json`). A fonte da verdade é o código dos controllers em
`back-end/src/main/java/com/scoutplay/ScoutPlay/controllers/` e o Swagger
(`http://localhost:8080/swagger-ui.html` com a aplicação no ar). Ao mudar uma rota, atualize este guia e a coleção.

## 1. Configuração

| Item | Valor |
|------|-------|
| URL do back-end | `VITE_BACKEND_URL` no front (padrão `http://localhost:8080`) |
| Cliente da API no front | `front-end/src/api/API.ts` |
| CORS | origens em `CORS_ALLOWED_ORIGINS`; o front roda em `http://localhost:3000` |
| Formato | JSON (`Content-Type: application/json`), exceto uploads (`multipart/form-data`) |

## 2. Autenticação

- `POST /api/login` e `POST /api/signup` gravam o JWT no cookie `HttpOnly` `access_token`. O corpo da resposta **não** traz o token.
- O front chama a API com `credentials: "include"`; o navegador envia o cookie sozinho. Não monte header `Authorization` no front.
- O back-end também aceita `Authorization: Bearer <token>` (útil para ferramentas que não guardam cookie).
- `GET /api/session` diz se a sessão é válida e devolve `{ "username": "...", "roles": ["ATLETA"] }`. Sem sessão: 401.
- `POST /api/logout` apaga o cookie.
- Papéis (`roles`): `ATLETA`, `OLHEIRO`, `RESPONSAVEL`. Rotas marcadas com papel retornam 403 para os demais.

## 3. Envelope de resposta

Toda resposta JSON vem em `ApiResponse<T>`:

```json
{ "success": true, "data": { }, "message": "Login realizado com sucesso", "timestamp": "2026-12-18T14:30:00Z" }
```

Datas (`timestamp`, `criadoEm`, `dataCriacao`) vêm em ISO-8601 com fuso (`Z` ou `-03:00`). No front, formate com `formatarDataHora` (`src/utils/formatarData.ts`), que mostra no fuso do navegador.

Erro:

```json
{ "success": false, "errorCode": "UNAUTHORIZED", "message": "Email ou senha inválidos", "timestamp": "..." }
```

No front, quando `success` for `false`, mostre `message` ao usuário.

| Status | `errorCode` | Quando |
|--------|-------------|--------|
| 400 | `VALIDATION_ERROR` / `INVALID_REQUEST` / `BAD_REQUEST` | Campo inválido (`data` traz `{campo: mensagem}` na validação) |
| 401 | `UNAUTHORIZED` | Sem sessão, sessão expirada ou credenciais inválidas no login |
| 403 | `FORBIDDEN` | Papel ou dono do recurso não confere |
| 404 | `RESOURCE_NOT_FOUND` | Usuário, post, comentário ou convite inexistente |
| 404 | `NOT_FOUND` | Rota inexistente (logado; sem login, rota fora do `permitAll` dá `401`) |
| 405 | `METHOD_NOT_ALLOWED` | Rota existe com outro método (ex.: `PUT /api/login`); cabeçalho `Allow` traz os aceitos |
| 409 | `CONFLICT` | E-mail/CPF/username já usado, ação repetida |
| 413 | `PAYLOAD_TOO_LARGE` | Upload (post ou avatar) acima do limite de 10MB (`spring.servlet.multipart.max-file-size`); `message` traz o limite |
| 429 | `RATE_LIMITED` | Mais de 10 req/min por IP em login, signup, forgot/reset-password; 20/min em `/api/ia/prompt` |
| 503 | `SERVICE_UNAVAILABLE` | Serviço externo (IA, e-mail) fora do ar |

## 4. Rotas

Legenda de acesso: **Público** (sem login), **Opcional** (público, mas a resposta muda com login), **Logado** (qualquer papel) ou o papel exigido.

### 4.1 Autenticação e conta (`AuthController`)

| Método | Rota | Acesso | Corpo | Resposta (`data`) |
|--------|------|--------|-------|-------------------|
| POST | `/api/signup` | Público | `nome`, `sobrenome?`, `email`, `senha` (8–72), `tipoConta` (`ATLETA`/`OLHEIRO`/`RESPONSAVEL`), `dataNascimento?` (`AAAA-MM-DD`), `cpf?` (11 dígitos), `telefone?`, `cep?` (8 dígitos), `peso?`, `altura?`, `posicao?`, `peDominante?`, `clubesAnteriores?` | `UserSummaryDTO` + cookie |
| POST | `/api/login` | Público | `email`, `senha` | `UserSummaryDTO` + cookie (401 se inválido) |
| POST | `/api/logout` | Público | — | `true` |
| GET | `/api/session` | Logado | — | `{ username, roles }` |
| POST | `/api/forgot-password` | Público | `email` | `null` (sempre 200; envia link com token por e-mail se a conta existir) |
| POST | `/api/reset-password` | Público | `token`, `novaSenha` (8–72) | `null` |

### 4.2 Perfil (`UserController`)

| Método | Rota | Acesso | Corpo / parâmetros | Resposta (`data`) |
|--------|------|--------|--------------------|-------------------|
| GET | `/api/user?user={username}` | Opcional | — | `UserProfileSummary` (posts, seguidores, `souSeguidor`, `naMinhaLista` (olheiro logado já tem o atleta na Minha Lista); `detalhesPerfil` sem CEP para visitantes) |
| PATCH | `/api/user/info` | Logado | `nome?`, `sobrenome?`, `username?` (campo ausente não muda; `fotoPerfil` → 400) | `UserProfileSummary` |
| PATCH | `/api/user` | Logado | `{ "config": { "posicao": "Atacante", "altura": 1.80 } }` | `{ id, userId, data }` |
| POST | `/api/profile-detail` | Logado | `{ "chave": "bio", "valor": "..." }` (valor ≤ 500) | `{ id, userId, data }` |
| DELETE | `/api/profile-detail` | Logado | `{ "chave": "bio" }` | `{ id, userId, data }` |
| POST | `/api/user/avatar` | Logado | multipart, campo `arquivo` (imagem) | `UserSummaryDTO` com `fotoPerfil` novo |
| DELETE | `/api/user` | Logado | `{ "senha": "..." }` | `true`; conta anonimizada e cookie apagado |

Chaves aceitas em `PATCH /api/user` e `/api/profile-detail` (`CamposPerfil`): `posicao`, `peDominante`, `altura`, `peso`,
`clubesAnteriores`, `empresa`, `regiao`, `bio` e `cep` (privado, só o dono vê). Outras chaves → 400.

### 4.3 Seguir, busca e avaliações

| Método | Rota | Acesso | Corpo / parâmetros | Resposta (`data`) |
|--------|------|--------|--------------------|-------------------|
| POST | `/api/user/{username}/seguir` | Logado | — | `true` |
| DELETE | `/api/user/{username}/seguir` | Logado | — | `true` |
| GET | `/api/atletas` | Público | `posicao?`, `peDominante?`, `nome?`, `page` (padrão 0) | lista de `AtletaCardDTO` |
| POST | `/api/user/{username}/avaliar` | `OLHEIRO` | `{ "nota": 8, "comentario": "..." }` (nota 1–10) | `AvaliacaoOutputDTO` |
| GET | `/api/user/{username}/avaliacoes` | Público | — | lista de `AvaliacaoOutputDTO` |

Avaliar: `comentario` até 500 caracteres (senão `400 VALIDATION_ERROR`); só contas de atleta e nunca a si mesmo (senão `409`); atleta inexistente `404`. Cada olheiro tem uma avaliação por atleta: avaliar de novo atualiza nota e comentário da mesma avaliação (mesmo `id`).

Busca de atletas: quando quem busca é `RESPONSAVEL`, cada card traz `situacaoConvite` (`NENHUM`, `PENDENTE` ou `ACEITO`), a mesma situação de `GET /api/user/{username}/responsavel`, para o front não fazer uma requisição por card. Para olheiro, atleta ou visitante o campo não aparece.

### 4.4 Shortlist do olheiro

| Método | Rota | Acesso | Resposta (`data`) |
|--------|------|--------|-------------------|
| GET | `/api/shortlist` | `OLHEIRO` | lista de `AtletaCardDTO` |
| POST | `/api/user/{username}/shortlist` | `OLHEIRO` | `null` |
| DELETE | `/api/user/{username}/shortlist` | `OLHEIRO` | `null` |

Adicionar à lista: só contas de atleta e nunca a si mesmo (senão `409`); atleta inexistente `404`.

### 4.5 Responsável por convite (D3)

O responsável convida; o vínculo só vale depois que o atleta aceita. Todas devolvem `ConviteResponsavelDTO`
(`{ responsavel, atletaUsername, status }`, com `status` em `PENDENTE`, `ACEITO`, `RECUSADO`, `CANCELADO`, `DESVINCULADO` ou `NENHUM`).

| Método | Rota | Acesso | O que faz |
|--------|------|--------|-----------|
| POST | `/api/user/{username}/responsavel` | `RESPONSAVEL` | Cria convite pendente para o atleta menor |
| GET | `/api/user/{username}/responsavel` | `RESPONSAVEL` | Situação do responsável logado com o atleta |
| DELETE | `/api/user/{username}/responsavel/convite` | `RESPONSAVEL` | Cancela o próprio convite pendente |
| DELETE | `/api/user/{username}/responsavel` | `RESPONSAVEL` | Desfaz o vínculo (só o responsável vinculado) |
| GET | `/api/convites-responsavel` | `ATLETA` | Lista convites recebidos (lista) |
| POST | `/api/convites-responsavel/{responsavelUsername}/aceitar` | `ATLETA` | Aceita; perfil passa a ter `possuiResponsavel=true` |
| POST | `/api/convites-responsavel/{responsavelUsername}/recusar` | `ATLETA` | Recusa |

### 4.6 Posts, comentários e curtidas (`PostController`)

`{postId}` e `{commentId}` são UUIDs. Note a barra final em `/api/post/`.

| Método | Rota | Acesso | Corpo / parâmetros | Resposta (`data`) |
|--------|------|--------|--------------------|-------------------|
| GET | `/api/post/?page=0&size=10` | Público | `size` 1–50 | lista de `PostDetailsDTO` |
| POST | `/api/post/` | Logado | multipart: `titulo` (≤ 120), `descricao?` (≤ 1000), `arquivo` (imagem/vídeo) | `PostDataOutputDTO` |
| GET | `/api/post/{postId}` | Opcional | — | `PostDetailsDTO` (`interacoes.deuLike` com login) |
| DELETE | `/api/post/{postId}` | Logado (autor) | — | `null` |
| POST | `/api/post/{postId}/like` | Logado | — | `true` |
| POST | `/api/post/{postId}/dislike` | Logado | — | `true` |
| GET | `/api/post/{postId}/comments` | Opcional | — | árvore de `CommentDataOutputDTO` (`euCurti` com login) |
| POST | `/api/post/{postId}/comment` | Logado | `{ "texto": "..." }` (≤ 1000) | `CommentDataOutputDTO` |
| POST | `/api/post/{postId}/comment/{commentId}/reply` | Logado | `{ "texto": "..." }` | `CommentDataOutputDTO` |
| POST | `/api/post/{postId}/comment/{commentId}/like` | Logado | — | `true` |
| POST | `/api/post/{postId}/comment/{commentId}/dislike` | Logado | — | `true` |

### 4.7 Arquivos (`MediaController`)

Respondem o arquivo em si (sem `ApiResponse`). Nome aceito: letras, números, `_`/`-` e extensão `jpg`, `jpeg`, `png`, `webp`, `mp4` ou `mov`.

| Método | Rota | Acesso | O que serve |
|--------|------|--------|-------------|
| GET | `/api/media/{filename}` | Público | Mídia de post (`uploads/media/`) |
| GET | `/api/avatar/{filename}` | Público | Foto de perfil (`uploads/avatars/`) |

### 4.8 IA (`AIController`)

| Método | Rota | Acesso | Corpo | Resposta (`data`) |
|--------|------|--------|-------|-------------------|
| POST | `/api/ia/prompt` | Logado | `{ "pergunta": "..." }` (≤ 500) | `{ "resposta": "..." }` |

Provedor definido por `IA_PROVIDER` (`ollama`, padrão, ou `anthropic`). Detalhes em `docs/ia-integracao.md` e `ia/README.md`.

## 5. Exemplo no front

```ts
const res = await fetch(`${import.meta.env.VITE_BACKEND_URL}/api/login`, {
  method: "POST",
  credentials: "include",
  headers: { "Content-Type": "application/json" },
  body: JSON.stringify({ email, senha }),
});
const body = await res.json();
if (!body.success) mostrarErro(body.message);
```

Use as funções já prontas em `front-end/src/api/API.ts` em vez de `fetch` solto.
