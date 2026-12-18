# IA — Copiloto ScoutPlay

Serviço Python (FastAPI) que responde às perguntas do Copiloto. O backend Spring chama
`POST /perguntar` em `app.ia.url` (padrão `http://localhost:8081`) quando a IA local (Ollama) está em uso.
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

Variável opcional: `IA_BASE_RAG` aponta para outro arquivo `.pkl` (padrão `ia/base_rag.pkl`).

## Regerar a base RAG

Abra `pesquisa/nb.ipynb` com o Jupyter a partir de `ia/pesquisa/` (os caminhos são relativos a essa pasta)
e rode as células. Ele lê `pesquisa/arquivos/Fundamentos-tecnicos-e-taticos-do-Futebol-FINAL.pdf`
e grava `ia/base_rag.pkl`. Exige `pdfplumber` e o Ollama com `embeddinggemma`.
