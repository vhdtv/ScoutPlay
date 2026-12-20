-- T24: tamanho das colunas de texto igual à validação dos DTOs.
-- ddl-auto=update não altera coluna existente, então bancos criados antes
-- deste ajuste continuam com VARCHAR(255). Rode uma vez no PostgreSQL:
--   psql -h <host> -U <usuario> -d <banco> -f 2026-12-20-tamanho-textos.sql
-- Idempotente: pode rodar de novo sem efeito.

-- Aumentar: 255 -> 1000 (CommentDataInputDTO.texto, PostDataInputDTO.descricao)
ALTER TABLE t_comentario ALTER COLUMN texto TYPE varchar(1000);
ALTER TABLE t_post ALTER COLUMN descricao TYPE varchar(1000);

-- Reduzir: 255 -> 120 (PostDataInputDTO.titulo). Só reduz se nenhum título
-- passar de 120 caracteres, para não cortar dado existente.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM t_post WHERE length(titulo) > 120) THEN
        ALTER TABLE t_post ALTER COLUMN titulo TYPE varchar(120);
    ELSE
        RAISE NOTICE 't_post.titulo mantido: há títulos com mais de 120 caracteres';
    END IF;
END $$;
