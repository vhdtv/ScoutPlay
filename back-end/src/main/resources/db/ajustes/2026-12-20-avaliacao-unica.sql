-- T26 (D6/D8): um olheiro tem no máximo uma avaliação por atleta.
-- A entidade Avaliacao declara o índice único uk_avaliacao_atleta_olheiro, mas em banco
-- que já tem avaliações duplicadas o ddl-auto=update não consegue criá-lo. Rode uma vez
-- no PostgreSQL, antes de subir o backend novo:
--   psql -h <host> -U <usuario> -d <banco> -f 2026-12-20-avaliacao-unica.sql
-- Idempotente: pode rodar de novo sem efeito.

BEGIN;

-- 1. Remove duplicatas: para cada (atleta, olheiro) fica só a avaliação mais recente
--    (maior atualizado_em; empate pelo maior id).
DELETE FROM t_avaliacao a
USING (
    SELECT id,
           ROW_NUMBER() OVER (
               PARTITION BY fk_atleta, fk_olheiro
               ORDER BY atualizado_em DESC NULLS LAST, id DESC
           ) AS posicao
    FROM t_avaliacao
) ordenadas
WHERE a.id = ordenadas.id
  AND ordenadas.posicao > 1;

-- 2. Cria o índice único, se ainda não existe (mesmo nome usado pela entidade).
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uk_avaliacao_atleta_olheiro') THEN
        ALTER TABLE t_avaliacao
            ADD CONSTRAINT uk_avaliacao_atleta_olheiro UNIQUE (fk_atleta, fk_olheiro);
    END IF;
END $$;

COMMIT;
