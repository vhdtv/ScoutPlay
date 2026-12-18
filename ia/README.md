# IA — Copiloto ScoutPlay

Serviço Python (FastAPI) que responde às perguntas do Copiloto. O backend Spring chama
`POST /perguntar` em `app.ia.url` (padrão `http://localhost:8081`) quando `app.ia.provider=ollama` (padrão).
Fica fora do `back-end/` para não ser empacotado no jar.

## Estrutura

| Caminho | Uso |
| --- | --- |
| `api.py` | Servidor FastAPI (`/perguntar`, `/health`). |
| `requirements.txt` | Dependências do servidor. |
| `base_rag.pkl` | Base RAG (chunks + embeddings do PDF de fundamentos táticos). Usada pelo `api.py`. |
| `pesquisa/` | Material de pesquisa, não usado em execução: notebooks, PDF de origem e CSVs (Brasileirão, Sofascore/Transfermarkt). |

## Como rodar

Pré-requisitos: Python 3.10+ e [Ollama](https://ollama.com) rodando (`ollama serve`) com os modelos:

```bash
ollama pull phi3:mini
ollama pull embeddinggemma:latest
```

Dentro de `ia/`:

```bash
pip install -r requirements.txt
uvicorn api:app --host 0.0.0.0 --port 8081
```

Teste rápido: `curl http://localhost:8081/health` deve devolver `{"status":"ok","rag_carregado":true}`.

Variáveis opcionais:

| Variável | Padrão | Uso |
| --- | --- | --- |
| `IA_LLM_MODEL` | `phi3:mini` | Modelo do Ollama que gera a resposta. |
| `IA_EMBED_MODEL` | `embeddinggemma:latest` | Modelo do Ollama para embeddings (o mesmo que gerou a base RAG). |
| `IA_BASE_RAG` | `ia/base_rag.pkl` | Outro arquivo `.pkl` de base RAG. |

## Provedor da IA no backend (D4)

`app.ia.provider` (variável `IA_PROVIDER`) escolhe quem responde:

- `ollama` (padrão): este serviço, local. O contexto vai com os nomes dos atletas para `IA_URL`; mantenha
  `IA_URL` apontando para uma máquina sua (localhost ou rede interna), senão os dados saem dela.
- `anthropic`: API externa, só se ativada explicitamente. Exige `ANTHROPIC_API_KEY`; o modelo vem de
  `ANTHROPIC_MODEL` (padrão `claude-haiku-4-5-20251001`). Atletas menores de 18 anos, ou sem data de
  nascimento, vão no contexto só como `Atleta menor de idade #N`, sem nome.

Só definir `ANTHROPIC_API_KEY` não troca o provedor.

## Regerar a base RAG

Abra `pesquisa/nb.ipynb` com o Jupyter a partir de `ia/pesquisa/` (os caminhos são relativos a essa pasta)
e rode as células. Ele lê `pesquisa/arquivos/Fundamentos-tecnicos-e-taticos-do-Futebol-FINAL.pdf`
e grava `ia/base_rag.pkl`. Exige `pdfplumber` e o Ollama com `embeddinggemma`.
