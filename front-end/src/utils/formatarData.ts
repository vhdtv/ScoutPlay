/**
 * Formata uma data vinda da API (ISO, ex.: "2026-12-18T18:24:57.123") para o
 * padrão brasileiro "18/12/2026 às 18:24". Se o valor não for uma data válida,
 * devolve o texto original para não esconder a informação.
 */
export function formatarDataHora(valor: string | Date): string {
	const data = valor instanceof Date ? valor : new Date(valor);
	if (Number.isNaN(data.getTime())) return String(valor);
	const dia = data.toLocaleDateString("pt-BR");
	const hora = data.toLocaleTimeString("pt-BR", {
		hour: "2-digit",
		minute: "2-digit",
	});
	return `${dia} às ${hora}`;
}
