/**
 * Altura do atleta é gravada em metros (ex.: "1.82"), como o cadastro envia.
 *
 * Valores acima de 3 são tratados como centímetros (ex.: "182"), porque o
 * formulário antigo pedia "Altura (cm)" e pode haver perfis gravados assim.
 */
const LIMITE_EM_METROS = 3;

/** Converte o texto digitado ("1,82", "1.82" ou "182") para metros. */
export function alturaEmMetros(valor: string | number | null | undefined) {
	if (valor === null || valor === undefined) return null;
	const numero = Number(String(valor).trim().replace(",", "."));
	if (!Number.isFinite(numero) || numero <= 0) return null;
	const metros = numero > LIMITE_EM_METROS ? numero / 100 : numero;
	return Math.round(metros * 100) / 100;
}

/**
 * Altura para preencher o campo do formulário: "1.82" vira "1,82" (sem "m").
 * Sem valor válido, texto vazio.
 */
export function alturaParaCampo(valor: string | number | null | undefined) {
	const metros = alturaEmMetros(valor);
	if (metros === null) return "";
	return metros.toLocaleString("pt-BR", {
		minimumFractionDigits: 2,
		maximumFractionDigits: 2,
	});
}

/** Formata a altura no padrão pt-BR: "1.82" vira "1,82 m". Sem valor válido, null. */
export function formatarAltura(valor: string | number | null | undefined) {
	const texto = alturaParaCampo(valor);
	return texto ? `${texto} m` : null;
}
